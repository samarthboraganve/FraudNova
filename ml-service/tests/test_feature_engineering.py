import numpy as np
import pandas as pd

from app.feature_engineering import CATEGORICAL_FEATURES, NUMERIC_FEATURES, RAW_COLUMNS, engineer
from tests.conftest import FRAUD, LEGIT


def frame(**overrides):
    row = dict(FRAUD)
    row.update(overrides)
    return pd.DataFrame([row], columns=RAW_COLUMNS)


def test_produces_exactly_the_model_columns():
    out = engineer(frame())
    assert list(out.columns) == NUMERIC_FEATURES + CATEGORICAL_FEATURES


def test_values_for_a_night_time_risky_transaction():
    out = engineer(frame()).iloc[0]
    assert out["is_night"] == 1.0
    assert out["is_weekend"] == 0.0
    assert out["risky_combo"] == 1.0
    assert out["log_amount"] == np.log1p(90000.0)
    assert out["velocity_ratio"] == 6 / 7
    assert out["failed_ratio"] == 3 / 7
    assert out["merchant_category"] == "ELECTRONICS"


def test_weekend_and_daytime_flags():
    out = engineer(frame(dayOfWeek=6, hourOfDay=14)).iloc[0]
    assert out["is_weekend"] == 1.0
    assert out["is_night"] == 0.0


def test_hour_is_cyclic():
    midnight = engineer(frame(hourOfDay=0)).iloc[0]
    late = engineer(frame(hourOfDay=23)).iloc[0]
    assert abs(midnight["hour_sin"] - late["hour_sin"]) < 0.3     # 23:00 and 00:00 are neighbours


def test_missing_and_garbage_values_become_nan_instead_of_crashing():
    out = engineer(frame(amountToAvgRatio=None, newDevice="maybe", hourOfDay="abc")).iloc[0]
    assert np.isnan(out["log_ratio"])
    assert np.isnan(out["new_device"])
    assert np.isnan(out["risky_combo"])
    assert np.isnan(out["hour_sin"])


def test_flags_accept_strings_and_numbers():
    out = engineer(frame(newDevice="True", countryMismatch=0)).iloc[0]
    assert out["new_device"] == 1.0
    assert out["country_mismatch"] == 0.0


def test_category_is_normalised_and_defaults_to_unknown():
    assert engineer(frame(merchantCategory=" gift_cards ")).iloc[0]["merchant_category"] == "GIFT_CARDS"
    assert engineer(frame(merchantCategory=None)).iloc[0]["merchant_category"] == "UNKNOWN"
    assert engineer(frame(merchantCategory="")).iloc[0]["merchant_category"] == "UNKNOWN"


def test_zero_counts_do_not_divide_by_zero():
    out = engineer(frame(txnCount1h=0)).iloc[0]
    assert out["velocity_ratio"] == 0.0
    assert out["failed_ratio"] == 0.0


def test_legit_row_is_calm():
    out = engineer(pd.DataFrame([LEGIT], columns=RAW_COLUMNS)).iloc[0]
    assert out["risky_combo"] == 0.0 and out["is_night"] == 0.0 and out["failed_ratio"] == 0.0
