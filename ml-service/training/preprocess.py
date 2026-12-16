"""Dataset loading and cleaning (step 1 of the training pipeline)."""
from pathlib import Path

import pandas as pd

from app.feature_engineering import RAW_COLUMNS

REQUIRED = ["transactionId", "accountId"] + RAW_COLUMNS + ["isFraud"]


def load_dataset(path) -> pd.DataFrame:
    path = Path(path)
    if not path.exists():
        raise FileNotFoundError(f"Dataset not found: {path}. Generate it with: python -m training.generate_dataset")
    df = pd.read_csv(path)
    missing = [c for c in REQUIRED if c not in df.columns]
    if missing:
        raise ValueError(f"Dataset is missing required columns: {missing}")
    return df


def clean(df: pd.DataFrame):
    """
    Returns (clean_df, report).
      - rows without an id or label are dropped (we cannot learn from them)
      - duplicate transaction ids are dropped
      - physically impossible values are dropped (negative amount, hour outside 0-23, ...)
      - missing FEATURE values are kept and counted: the model pipeline imputes them (median / UNKNOWN),
        so a transaction with one unknown field is still scored instead of thrown away.
    """
    report = {"rowsIn": int(len(df))}
    df = df.copy()

    df["isFraud"] = pd.to_numeric(df["isFraud"], errors="coerce")
    df = df.dropna(subset=["transactionId", "accountId", "isFraud"])
    df = df[df["isFraud"].isin([0, 1])].copy()
    df["isFraud"] = df["isFraud"].astype(int)

    before = len(df)
    df = df.drop_duplicates(subset=["transactionId"])
    report["duplicatesDropped"] = int(before - len(df))

    amount = pd.to_numeric(df["amount"], errors="coerce")
    hour = pd.to_numeric(df["hourOfDay"], errors="coerce")
    dow = pd.to_numeric(df["dayOfWeek"], errors="coerce")
    valid = (amount > 0) & (hour.between(0, 23) | hour.isna()) & (dow.between(1, 7) | dow.isna())
    for column in ("txnCount10m", "txnCount1h", "txnCount24h", "failedAttempts1h", "amountToAvgRatio"):
        valid &= (pd.to_numeric(df[column], errors="coerce").fillna(0) >= 0)
    report["invalidRowsDropped"] = int((~valid).sum())
    df = df[valid]

    report["missingValuesKept"] = {c: int(df[c].isna().sum()) for c in RAW_COLUMNS if df[c].isna().any()}
    report["rowsOut"] = int(len(df))
    report["fraudRate"] = float(df["isFraud"].mean()) if len(df) else float("nan")
    return df.reset_index(drop=True), report
