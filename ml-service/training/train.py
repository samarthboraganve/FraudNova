"""
Training pipeline:  python -m training.train

  1. load the dataset (generate it first if it does not exist)      4. compare candidate models with cross-validation
  2. clean it (drop impossible rows, keep and count missing values)  5. pick a probability threshold on out-of-fold predictions
  3. split into train / test BY ACCOUNT (no account in both)        6. evaluate once on the untouched test set, save artifacts

Everything the model needs (feature engineering, imputation, scaling, one-hot encoding, classifier) is ONE scikit-learn
Pipeline saved as ONE joblib file, so serving cannot drift from training.
"""
import argparse
import json
import platform
from datetime import datetime, timezone
from pathlib import Path

import joblib
import numpy as np
import pandas as pd
import sklearn
from sklearn.base import clone
from sklearn.compose import ColumnTransformer
from sklearn.ensemble import HistGradientBoostingClassifier
from sklearn.impute import SimpleImputer
from sklearn.inspection import permutation_importance
from sklearn.linear_model import LogisticRegression
from sklearn.model_selection import GroupShuffleSplit, StratifiedGroupKFold, cross_val_predict, cross_validate
from sklearn.pipeline import Pipeline
from sklearn.preprocessing import FunctionTransformer, OneHotEncoder, StandardScaler

from app.feature_engineering import CATEGORICAL_FEATURES, NUMERIC_FEATURES, RAW_COLUMNS, engineer
from training.evaluate import best_f1_threshold, calibration_bands, evaluate
from training.generate_dataset import generate_transactions
from training.preprocess import clean, load_dataset

DEFAULT_VERSION = "v1.0.0"


def build_pipeline(estimator) -> Pipeline:
    numeric = Pipeline([
        ("impute", SimpleImputer(strategy="median", keep_empty_features=True)),   # missing-value handling
        ("scale", StandardScaler()),
    ])
    preprocess = ColumnTransformer([
        ("num", numeric, NUMERIC_FEATURES),
        ("cat", OneHotEncoder(handle_unknown="ignore", sparse_output=False), CATEGORICAL_FEATURES),
    ])
    return Pipeline([
        ("engineer", FunctionTransformer(engineer)),
        ("prep", preprocess),
        ("model", estimator),
    ])


def candidates(seed: int) -> dict:
    return {
        "logistic_regression": LogisticRegression(max_iter=2000, C=1.0),
        "hist_gradient_boosting": HistGradientBoostingClassifier(
            max_iter=250, learning_rate=0.08, max_leaf_nodes=31, l2_regularization=1.0,
            early_stopping=True, validation_fraction=0.15, n_iter_no_change=20, random_state=seed),
    }


def train(data_path="data/transactions.csv", output_dir="models", version=DEFAULT_VERSION, seed=42,
          test_size=0.25, accounts=2000, days=60, regenerate=False, verbose=True) -> dict:
    log = print if verbose else (lambda *a, **k: None)
    data_path, output_dir = Path(data_path), Path(output_dir)

    # 1. load
    if regenerate or not data_path.exists():
        log(f"Generating synthetic dataset ({accounts} accounts, {days} days, seed {seed}) ...")
        data_path.parent.mkdir(parents=True, exist_ok=True)
        generate_transactions(accounts, days, seed).to_csv(data_path, index=False)
    raw = load_dataset(data_path)

    # 2. clean
    df, report = clean(raw)
    log(f"Loaded {report['rowsIn']:,} rows -> {report['rowsOut']:,} after cleaning "
        f"({report['fraudRate']:.2%} fraud). Missing values kept for imputation: {report['missingValuesKept']}")

    # 3. split by account
    X, y, groups = df[RAW_COLUMNS], df["isFraud"].to_numpy(), df["accountId"].to_numpy()
    splitter = GroupShuffleSplit(n_splits=1, test_size=test_size, random_state=seed)
    train_idx, test_idx = next(splitter.split(X, y, groups))
    X_train, y_train, g_train = X.iloc[train_idx], y[train_idx], groups[train_idx]
    X_test, y_test = X.iloc[test_idx], y[test_idx]
    log(f"Train: {len(train_idx):,} rows ({y_train.mean():.2%} fraud) | Test: {len(test_idx):,} rows ({y_test.mean():.2%} fraud)")

    # 4. compare candidates with cross-validation on the training part only
    cv = StratifiedGroupKFold(n_splits=5, shuffle=True, random_state=seed)
    cv_results = {}
    for name, estimator in candidates(seed).items():
        scores = cross_validate(build_pipeline(estimator), X_train, y_train, groups=g_train, cv=cv,
                                scoring={"prAuc": "average_precision", "rocAuc": "roc_auc"})
        cv_results[name] = {"prAuc": round(float(scores["test_prAuc"].mean()), 4),
                            "rocAuc": round(float(scores["test_rocAuc"].mean()), 4)}
        log(f"  CV {name:<24} PR-AUC {cv_results[name]['prAuc']:.4f}  ROC-AUC {cv_results[name]['rocAuc']:.4f}")
    best_name = max(cv_results, key=lambda n: cv_results[n]["prAuc"])
    log(f"Selected: {best_name} (highest cross-validated PR-AUC; PR-AUC is the honest metric for rare fraud)")

    # 5. threshold from out-of-fold predictions (never from the test set)
    best_pipeline = build_pipeline(candidates(seed)[best_name])
    oof = cross_val_predict(clone(best_pipeline), X_train, y_train, groups=g_train, cv=cv, method="predict_proba")[:, 1]
    threshold = best_f1_threshold(y_train, oof)

    # 6. final fit + one evaluation on the untouched test set
    best_pipeline.fit(X_train, y_train)
    proba = best_pipeline.predict_proba(X_test)[:, 1]
    metrics = evaluate(y_test, proba, threshold)
    default_metrics = evaluate(y_test, proba, 0.5)
    bands = calibration_bands(y_test, proba)

    sample = X_test.sample(n=min(8000, len(X_test)), random_state=seed)
    importance = permutation_importance(best_pipeline, sample, y_test[X_test.index.get_indexer(sample.index)],
                                        scoring="average_precision", n_repeats=3, random_state=seed, n_jobs=1)
    ranked = sorted(zip(RAW_COLUMNS, importance.importances_mean), key=lambda p: -p[1])
    feature_importance = {name: round(float(value), 4) for name, value in ranked}

    transformed = np.asarray(best_pipeline[:-1].transform(X_train), dtype=float)
    explainer_info = {"featureNames": [str(n) for n in best_pipeline.named_steps["prep"].get_feature_names_out()],
                      "means": [round(float(m), 8) for m in transformed.mean(axis=0)]}

    cm = metrics["confusionMatrix"]
    log("\nTest-set results (threshold %.3f):" % threshold)
    log(f"  precision {metrics['precision']:.3f}  recall {metrics['recall']:.3f}  F1 {metrics['f1']:.3f}  "
        f"ROC-AUC {metrics['rocAuc']:.3f}  PR-AUC {metrics['prAuc']:.3f}  Brier {metrics['brierScore']:.4f}")
    log(f"  confusion matrix: TN {cm['trueNegative']:,}  FP {cm['falsePositive']:,}  FN {cm['falseNegative']:,}  TP {cm['truePositive']:,}")

    metadata = {
        "modelVersion": version,
        "trainedAt": datetime.now(timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ"),
        "algorithm": best_name,
        "threshold": metrics["threshold"],
        "labels": {"positive": "FRAUD", "negative": "LEGITIMATE"},
        "features": RAW_COLUMNS,
        "metrics": metrics,
        "metricsAtThreshold0.5": {k: default_metrics[k] for k in ("precision", "recall", "f1")},
        "crossValidation": {"selectionMetric": "prAuc", "candidates": cv_results},
        "calibration": bands,
        "featureImportance": feature_importance,
        "explainer": explainer_info,
        "dataset": {"source": "synthetic (training/generate_dataset.py)", "seed": seed, "cleaning": report,
                    "trainRows": int(len(train_idx)), "testRows": int(len(test_idx)),
                    "trainFraudRate": round(float(y_train.mean()), 4), "testFraudRate": round(float(y_test.mean()), 4)},
        "libraries": {"python": platform.python_version(), "scikit-learn": sklearn.__version__,
                      "pandas": pd.__version__, "numpy": np.__version__},
    }
    output_dir.mkdir(parents=True, exist_ok=True)
    joblib.dump(best_pipeline, output_dir / "model.joblib", compress=3)
    (output_dir / "metadata.json").write_text(json.dumps(metadata, indent=2))
    log(f"\nSaved {output_dir / 'model.joblib'} and metadata.json (version {version})")
    return metadata


def main():
    p = argparse.ArgumentParser(description="Train the FraudNova fraud model")
    p.add_argument("--data", default="data/transactions.csv")
    p.add_argument("--output-dir", default="models")
    p.add_argument("--version", default=DEFAULT_VERSION)
    p.add_argument("--seed", type=int, default=42)
    p.add_argument("--test-size", type=float, default=0.25)
    p.add_argument("--accounts", type=int, default=2000)
    p.add_argument("--days", type=int, default=60)
    p.add_argument("--regenerate", action="store_true", help="regenerate the dataset even if the CSV exists")
    a = p.parse_args()
    train(a.data, a.output_dir, a.version, a.seed, a.test_size, a.accounts, a.days, a.regenerate)


if __name__ == "__main__":
    main()
