"""
Feature engineering shared by TRAINING and SERVING.

The Java fraud-service sends 11 "raw" features (see docs/ML_CONTRACT.md). This module turns them into the
columns the model actually learns from (log amounts, cyclic hour, ratios, flags). It is placed as the first
step of the scikit-learn Pipeline, so the exact same code runs when the model is trained and when it predicts.
That removes "training/serving skew", one of the most common causes of ML models that look great in a notebook
and misbehave in production.
"""
import numpy as np
import pandas as pd

RAW_NUMERIC = ["amount", "amountToAvgRatio", "hourOfDay", "dayOfWeek",
               "txnCount10m", "txnCount1h", "txnCount24h", "failedAttempts1h"]
RAW_BOOLEAN = ["newDevice", "countryMismatch"]
RAW_CATEGORICAL = ["merchantCategory"]
RAW_COLUMNS = RAW_NUMERIC + RAW_BOOLEAN + RAW_CATEGORICAL

NUMERIC_FEATURES = [
    "log_amount", "log_ratio", "hour_sin", "hour_cos", "is_night", "is_weekend",
    "txn_count_10m", "txn_count_1h", "txn_count_24h", "failed_attempts_1h",
    "velocity_ratio", "failed_ratio", "new_device", "country_mismatch", "risky_combo",
]
CATEGORICAL_FEATURES = ["merchant_category"]


def _to_flag(series: pd.Series) -> pd.Series:
    """True/False/1/0/'True'... -> 1.0/0.0; anything else (None, NaN, garbage) -> NaN (imputed later)."""
    def convert(value):
        if value is True or value in (1, "1", "True", "true", "TRUE"):
            return 1.0
        if value is False or value in (0, "0", "False", "false", "FALSE"):
            return 0.0
        return np.nan
    return series.astype("object").map(convert).astype(float)


def _num(df: pd.DataFrame, column: str) -> pd.Series:
    return pd.to_numeric(df[column], errors="coerce").astype(float)


def engineer(df: pd.DataFrame) -> pd.DataFrame:
    """Raw contract columns in, model features out. Missing or invalid inputs become NaN (imputed by the pipeline)."""
    amount = _num(df, "amount").clip(lower=0)
    ratio = _num(df, "amountToAvgRatio").clip(lower=0)
    hour = _num(df, "hourOfDay")
    dow = _num(df, "dayOfWeek")
    c10 = _num(df, "txnCount10m")
    c1h = _num(df, "txnCount1h")
    c24 = _num(df, "txnCount24h")
    failed = _num(df, "failedAttempts1h")
    new_device = _to_flag(df["newDevice"])
    mismatch = _to_flag(df["countryMismatch"])

    out = pd.DataFrame(index=df.index)
    out["log_amount"] = np.log1p(amount)
    out["log_ratio"] = np.log1p(ratio)
    out["hour_sin"] = np.sin(2 * np.pi * hour / 24.0)
    out["hour_cos"] = np.cos(2 * np.pi * hour / 24.0)
    out["is_night"] = ((hour >= 0) & (hour <= 5)).astype(float).where(hour.notna())
    out["is_weekend"] = (dow >= 6).astype(float).where(dow.notna())
    out["txn_count_10m"] = c10
    out["txn_count_1h"] = c1h
    out["txn_count_24h"] = c24
    out["failed_attempts_1h"] = failed
    out["velocity_ratio"] = (c10 / c1h).where(c1h > 0, 0.0)
    out["failed_ratio"] = (failed / c1h).where(c1h > 0, 0.0)
    out["new_device"] = new_device
    out["country_mismatch"] = mismatch
    out["risky_combo"] = new_device * mismatch

    category = df["merchantCategory"].astype("object").where(df["merchantCategory"].notna(), "UNKNOWN")
    category = category.astype(str).str.strip().str.upper()
    out["merchant_category"] = category.where(category != "", "UNKNOWN")
    return out
