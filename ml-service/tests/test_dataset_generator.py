import pandas as pd

from training.generate_dataset import generate_transactions


def test_same_seed_gives_the_same_dataset():
    a = generate_transactions(n_accounts=60, days=40, seed=11)
    b = generate_transactions(n_accounts=60, days=40, seed=11)
    pd.testing.assert_frame_equal(a, b)


def test_different_seed_gives_different_data():
    a = generate_transactions(n_accounts=60, days=40, seed=11)
    b = generate_transactions(n_accounts=60, days=40, seed=12)
    assert not a.equals(b)


def test_fraud_rate_is_realistically_low_but_learnable():
    df = generate_transactions(n_accounts=400, days=60, seed=3)
    assert 0.01 <= df["isFraud"].mean() <= 0.06


def test_feature_values_respect_the_contract():
    df = generate_transactions(n_accounts=200, days=60, seed=5, missing_rate=0)
    assert df["hourOfDay"].between(0, 23).all()
    assert df["dayOfWeek"].between(1, 7).all()
    assert (df["amount"] > 0).all() and (df["amountToAvgRatio"] >= 0).all()
    assert (df["txnCount10m"] >= 1).all()
    assert (df["txnCount10m"] <= df["txnCount1h"]).all() and (df["txnCount1h"] <= df["txnCount24h"]).all()
    assert (df["failedAttempts1h"] <= df["txnCount1h"]).all()
    assert df["transactionId"].is_unique


def test_dirty_data_is_injected_on_request():
    dirty = generate_transactions(n_accounts=200, days=60, seed=5, missing_rate=0.02)
    clean = generate_transactions(n_accounts=200, days=60, seed=5, missing_rate=0)
    assert dirty["merchantCategory"].isna().sum() > 0
    assert clean["merchantCategory"].isna().sum() == 0


def test_fraud_looks_different_from_legitimate_traffic():
    df = generate_transactions(n_accounts=400, days=60, seed=3, missing_rate=0)
    fraud, legit = df[df.isFraud == 1], df[df.isFraud == 0]
    assert fraud["txnCount10m"].mean() > legit["txnCount10m"].mean()
    assert fraud["newDevice"].mean() > legit["newDevice"].mean()
    assert fraud["amountToAvgRatio"].mean() > legit["amountToAvgRatio"].mean()


def test_legitimate_traffic_is_not_trivially_clean():
    """Travel, new phones and failed payments exist among legitimate transactions, so the task is not trivial."""
    df = generate_transactions(n_accounts=400, days=60, seed=3, missing_rate=0)
    legit = df[df.isFraud == 0]
    assert legit["countryMismatch"].sum() > 0
    assert legit["failedAttempts1h"].gt(0).sum() > 0
    assert (legit["newDevice"].mean()) > 0.02
