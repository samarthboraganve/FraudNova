"""Model evaluation: the metrics the project requires, plus calibration (does 0.9 really mean "very likely fraud"?)."""
import numpy as np
import pandas as pd
from sklearn.metrics import (average_precision_score, brier_score_loss, confusion_matrix, f1_score,
                             precision_recall_curve, precision_score, recall_score, roc_auc_score)


def best_f1_threshold(y_true, proba) -> float:
    """Probability threshold that maximises F1 (used for the FRAUD/LEGITIMATE label)."""
    precision, recall, thresholds = precision_recall_curve(y_true, proba)
    f1 = 2 * precision[:-1] * recall[:-1] / np.clip(precision[:-1] + recall[:-1], 1e-12, None)
    return float(thresholds[int(np.argmax(f1))])


def evaluate(y_true, proba, threshold: float) -> dict:
    y_true = np.asarray(y_true)
    proba = np.asarray(proba)
    predicted = (proba >= threshold).astype(int)
    tn, fp, fn, tp = confusion_matrix(y_true, predicted, labels=[0, 1]).ravel()
    return {
        "threshold": round(float(threshold), 4),
        "precision": round(float(precision_score(y_true, predicted, zero_division=0)), 4),
        "recall": round(float(recall_score(y_true, predicted, zero_division=0)), 4),
        "f1": round(float(f1_score(y_true, predicted, zero_division=0)), 4),
        "rocAuc": round(float(roc_auc_score(y_true, proba)), 4),
        "prAuc": round(float(average_precision_score(y_true, proba)), 4),
        "brierScore": round(float(brier_score_loss(y_true, proba)), 5),
        "confusionMatrix": {"trueNegative": int(tn), "falsePositive": int(fp),
                            "falseNegative": int(fn), "truePositive": int(tp)},
        "support": {"legitimate": int((y_true == 0).sum()), "fraud": int((y_true == 1).sum())},
    }


def calibration_bands(y_true, proba) -> list:
    """Observed fraud rate inside probability bands. A well-calibrated model has a rate close to the band."""
    df = pd.DataFrame({"y": np.asarray(y_true), "p": np.asarray(proba)})
    bins = [0.0, 0.05, 0.2, 0.5, 0.8, 1.0000001]
    labels = ["0.00-0.05", "0.05-0.20", "0.20-0.50", "0.50-0.80", "0.80-1.00"]
    df["band"] = pd.cut(df["p"], bins=bins, labels=labels, right=False)
    rows = []
    for label, group in df.groupby("band", observed=False):
        rows.append({"band": str(label), "count": int(len(group)),
                     "meanPredicted": round(float(group["p"].mean()), 4) if len(group) else None,
                     "observedFraudRate": round(float(group["y"].mean()), 4) if len(group) else None})
    return rows
