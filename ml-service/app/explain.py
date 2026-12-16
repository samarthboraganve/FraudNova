"""
SHAP explanations: WHY did the model give this probability?

SHAP splits a prediction into one additive contribution per feature (in log-odds, the space where the model is linear):
    log-odds = base value + sum of contributions        probability = 1 / (1 + e^-log-odds)
Positive contributions push towards fraud, negative ones towards legitimate.

The model learns from ~26 engineered columns (log amount, hour sin/cos, one-hot categories ...), which are meaningless to an
analyst. Because SHAP values are additive, we can add them up per original RAW feature (e.g. hour_sin + hour_cos + is_night
-> hourOfDay) without losing the additivity guarantee. A column built from two raw features (velocity_ratio uses txnCount10m
and txnCount1h) is split equally between them.
"""
import math

import numpy as np
import pandas as pd
from sklearn.ensemble import HistGradientBoostingClassifier
from sklearn.linear_model import LogisticRegression

from app.feature_engineering import RAW_COLUMNS

SOURCES = {
    "log_amount": ["amount"], "log_ratio": ["amountToAvgRatio"],
    "hour_sin": ["hourOfDay"], "hour_cos": ["hourOfDay"], "is_night": ["hourOfDay"], "is_weekend": ["dayOfWeek"],
    "txn_count_10m": ["txnCount10m"], "txn_count_1h": ["txnCount1h"], "txn_count_24h": ["txnCount24h"],
    "failed_attempts_1h": ["failedAttempts1h"],
    "velocity_ratio": ["txnCount10m", "txnCount1h"], "failed_ratio": ["failedAttempts1h", "txnCount1h"],
    "new_device": ["newDevice"], "country_mismatch": ["countryMismatch"],
    "risky_combo": ["newDevice", "countryMismatch"],
}
CATEGORY_PREFIX = "merchant_category_"


class ExplanationNotSupported(RuntimeError):
    pass


def _sigmoid(x: float) -> float:
    return 1.0 / (1.0 + math.exp(-x))


class ShapExplainer:
    def __init__(self, pipeline, metadata: dict):
        self.preprocess = pipeline[:-1]
        self.model = pipeline.named_steps["model"]
        self.names = list(pipeline.named_steps["prep"].get_feature_names_out())

        if isinstance(self.model, HistGradientBoostingClassifier):
            try:
                import shap
            except ImportError as exc:
                raise ExplanationNotSupported("the 'shap' package is not installed (pip install -r requirements.txt)") from exc
            self.kind = "tree"
            self._tree = shap.TreeExplainer(self.model)
            self.base_value = float(np.ravel(self._tree.expected_value)[0])
        elif isinstance(self.model, LogisticRegression):
            means = metadata.get("explainer", {}).get("means")
            if not means or len(means) != len(self.names):
                raise ExplanationNotSupported("model metadata has no explainer means; retrain with: python -m training.train")
            self.kind = "linear"
            self._coef = self.model.coef_[0]
            self._means = np.asarray(means, dtype=float)
            self.base_value = float(self.model.intercept_[0] + self._coef @ self._means)   # exact SHAP for a linear model
        else:
            raise ExplanationNotSupported(f"no explainer for {type(self.model).__name__}")

    def _shap_row(self, frame: pd.DataFrame) -> np.ndarray:
        x = np.asarray(self.preprocess.transform(frame), dtype=float)
        if self.kind == "tree":
            return np.asarray(self._tree.shap_values(x))[0]
        return self._coef * (x[0] - self._means)

    def explain(self, features: dict) -> dict:
        frame = pd.DataFrame([features], columns=RAW_COLUMNS)
        row = self._shap_row(frame)

        per_raw = {column: 0.0 for column in RAW_COLUMNS}
        for name, value in zip(self.names, row):
            key = name.split("__", 1)[1]
            sources = ["merchantCategory"] if key.startswith(CATEGORY_PREFIX) else SOURCES[key]
            for source in sources:
                per_raw[source] += float(value) / len(sources)

        log_odds = self.base_value + sum(per_raw.values())
        total = sum(abs(v) for v in per_raw.values()) or 1.0
        factors = []
        for column, contribution in sorted(per_raw.items(), key=lambda kv: -abs(kv[1])):
            value = features.get(column)
            if column == "merchantCategory" and not value:
                value = "UNKNOWN"
            factors.append({
                "feature": column, "value": value, "contribution": round(contribution, 4),
                "direction": "increases" if contribution >= 0 else "decreases",
                "impactPercent": round(abs(contribution) / total * 100, 1),
            })
        return {
            "baseValue": round(self.base_value, 4), "baseProbability": round(_sigmoid(self.base_value), 6),
            "logOdds": round(log_odds, 4), "probability": round(_sigmoid(log_odds), 6),
            "unit": "log-odds", "factors": factors,
        }
