import pandas as pd
import pytest

from app.feature_engineering import RAW_COLUMNS
from tests.conftest import LEGIT
from training.preprocess import clean, load_dataset


def rows(n=5):
    data = []
    for i in range(n):
        row = dict(LEGIT)
        row.update(transactionId=f"T{i}", accountId="A1", isFraud=0)
        data.append(row)
    return pd.DataFrame(data)


def test_drops_duplicates_bad_values_and_unlabelled_rows_but_keeps_missing_features():
    df = rows(6)
    df.loc[1, "transactionId"] = "T0"                      # duplicate id
    df.loc[2, "amount"] = -5                               # impossible
    df.loc[3, "hourOfDay"] = 99                            # impossible
    df.loc[4, "isFraud"] = None                            # no label
    df.loc[5, "amountToAvgRatio"] = None                   # missing feature: must be KEPT
    cleaned, report = clean(df)
    assert list(cleaned["transactionId"]) == ["T0", "T5"]
    assert report["duplicatesDropped"] == 1
    assert report["invalidRowsDropped"] == 2
    assert report["missingValuesKept"] == {"amountToAvgRatio": 1}
    assert report["rowsIn"] == 6 and report["rowsOut"] == 2


def test_label_must_be_binary():
    df = rows(3)
    df.loc[0, "isFraud"] = 2
    cleaned, _ = clean(df)
    assert len(cleaned) == 2


def test_load_dataset_reports_missing_file_and_missing_columns(tmp_path):
    with pytest.raises(FileNotFoundError):
        load_dataset(tmp_path / "nope.csv")
    bad = tmp_path / "bad.csv"
    pd.DataFrame({"amount": [1]}).to_csv(bad, index=False)
    with pytest.raises(ValueError, match="missing required columns"):
        load_dataset(bad)


def test_roundtrip_through_csv(tmp_path):
    path = tmp_path / "ok.csv"
    rows(4).to_csv(path, index=False)
    cleaned, _ = clean(load_dataset(path))
    assert set(RAW_COLUMNS) <= set(cleaned.columns)
