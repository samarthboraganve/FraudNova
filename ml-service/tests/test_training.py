import json

import joblib
import numpy as np
import pandas as pd

from app.feature_engineering import RAW_COLUMNS
from tests.conftest import FRAUD, LEGIT
from training.evaluate import best_f1_threshold, calibration_bands, evaluate


def test_training_writes_both_artifacts(trained):
    assert (trained["dir"] / "model.joblib").stat().st_size > 1000
    on_disk = json.loads((trained["dir"] / "metadata.json").read_text())
    assert on_disk["modelVersion"] == "v-test"
    assert on_disk["features"] == RAW_COLUMNS


def test_required_metrics_are_reported(trained):
    m = trained["meta"]["metrics"]
    for key in ("precision", "recall", "f1", "rocAuc", "prAuc", "brierScore", "confusionMatrix", "threshold"):
        assert key in m
    cm = m["confusionMatrix"]
    assert {"trueNegative", "falsePositive", "falseNegative", "truePositive"} == set(cm)
    assert sum(cm.values()) == trained["meta"]["dataset"]["testRows"]


def test_model_is_clearly_better_than_chance(trained):
    m = trained["meta"]["metrics"]
    assert m["rocAuc"] > 0.95
    assert m["prAuc"] > 0.7
    assert m["recall"] > 0.7 and m["precision"] > 0.7


def test_split_has_no_overlap_and_both_classes_in_both_parts(trained):
    d = trained["meta"]["dataset"]
    assert d["trainRows"] + d["testRows"] == d["cleaning"]["rowsOut"]
    assert d["trainFraudRate"] > 0 and d["testFraudRate"] > 0


def test_candidate_models_were_compared(trained):
    cv = trained["meta"]["crossValidation"]
    assert set(cv["candidates"]) == {"logistic_regression", "hist_gradient_boosting"}
    assert trained["meta"]["algorithm"] in cv["candidates"]


def test_feature_importance_covers_every_raw_feature(trained):
    assert set(trained["meta"]["featureImportance"]) == set(RAW_COLUMNS)


def test_probabilities_are_calibrated_in_the_high_band(trained):
    bands = {b["band"]: b for b in trained["meta"]["calibration"]}
    top = bands["0.80-1.00"]
    assert top["count"] > 0
    assert top["observedFraudRate"] > 0.7        # when the model says "very likely fraud" it usually is


def test_saved_pipeline_scores_obvious_cases_sensibly(trained):
    model = joblib.load(trained["dir"] / "model.joblib")
    frame = pd.DataFrame([FRAUD, LEGIT], columns=RAW_COLUMNS)
    fraud_p, legit_p = model.predict_proba(frame)[:, 1]
    assert fraud_p > 0.5 > legit_p
    assert 0.0 <= legit_p <= fraud_p <= 1.0


def test_pipeline_survives_missing_values_and_unknown_categories(trained):
    model = joblib.load(trained["dir"] / "model.joblib")
    row = dict(LEGIT, amountToAvgRatio=None, newDevice=None, merchantCategory="SOMETHING_NEW")
    p = model.predict_proba(pd.DataFrame([row], columns=RAW_COLUMNS))[0, 1]
    assert np.isfinite(p) and 0.0 <= p <= 1.0


def test_evaluate_computes_known_values():
    y = [0, 0, 0, 0, 1, 1, 1, 1]
    p = [0.1, 0.2, 0.6, 0.3, 0.9, 0.8, 0.4, 0.7]       # one false positive (0.6), one false negative (0.4)
    m = evaluate(y, p, 0.5)
    assert m["confusionMatrix"] == {"trueNegative": 3, "falsePositive": 1, "falseNegative": 1, "truePositive": 3}
    assert m["precision"] == 0.75 and m["recall"] == 0.75 and m["f1"] == 0.75
    assert m["support"] == {"legitimate": 4, "fraud": 4}


def test_best_threshold_separates_a_perfectly_separable_set():
    y = [0, 0, 0, 1, 1, 1]
    p = [0.05, 0.1, 0.2, 0.7, 0.8, 0.9]
    t = best_f1_threshold(y, p)
    assert 0.2 < t <= 0.7
    assert evaluate(y, p, t)["f1"] == 1.0


def test_calibration_bands_cover_every_row():
    bands = calibration_bands([0, 1, 0, 1], [0.01, 0.99, 0.3, 0.6])
    assert sum(b["count"] for b in bands) == 4
