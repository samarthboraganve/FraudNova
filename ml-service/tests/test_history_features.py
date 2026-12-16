"""The Python port must behave exactly like the Java FeatureExtractor (these cases mirror FeatureExtractorTest.java)."""
import random
from datetime import datetime, timezone

import pytest

from training.history_features import account_features, extract_features

NOW = datetime(2026, 11, 20, 3, 30, tzinfo=timezone.utc).timestamp()   # a Friday, 03:30 UTC
MIN, HOUR, DAY = 60, 3600, 86400


def tx(amount, country="IN", device="dev-1", failed=False):
    return {"t": NOW, "amount": amount, "country": country, "device": device, "failed": failed, "merchantCategory": "ELECTRONICS"}


def past(amount, ago, country="IN", device="dev-1", failed=False):
    return {"t": NOW - ago, "amount": amount, "country": country, "device": device, "failed": failed}


def test_first_ever_transaction_has_neutral_features():
    f = extract_features(tx(1000.0), [])
    assert f["amountToAvgRatio"] == 1.0
    assert (f["txnCount10m"], f["txnCount1h"], f["txnCount24h"], f["failedAttempts1h"]) == (1, 1, 1, 0)
    assert f["newDevice"] is True
    assert f["countryMismatch"] is False


def test_time_features_use_utc():
    f = extract_features(tx(10.0), [])
    assert f["hourOfDay"] == 3
    assert f["dayOfWeek"] == 5 == datetime.fromtimestamp(NOW, tz=timezone.utc).isoweekday()
    assert f["merchantCategory"] == "ELECTRONICS"


def test_counts_include_the_current_transaction_and_respect_windows():
    history = [past(100, 3 * MIN), past(100, 30 * MIN), past(100, 5 * HOUR), past(100, 30 * HOUR)]
    f = extract_features(tx(100.0), history)
    assert (f["txnCount10m"], f["txnCount1h"], f["txnCount24h"]) == (2, 3, 4)


def test_ratio_is_amount_over_recent_average():
    history = [past(100, DAY), past(300, 2 * DAY)]       # average 200
    assert extract_features(tx(1000.0), history)["amountToAvgRatio"] == 5.0


def test_failed_attempts_count_history_and_current():
    history = [past(10, 10 * MIN, failed=True), past(10, 20 * MIN), past(10, 3 * HOUR, failed=True)]
    assert extract_features(tx(10.0, failed=True), history)["failedAttempts1h"] == 2


def test_detects_new_device_and_country_mismatch():
    history = [past(100, DAY)]
    known = extract_features(tx(100.0), history)
    assert (known["newDevice"], known["countryMismatch"]) == (False, False)
    odd = extract_features(tx(100.0, country="RU", device="dev-9"), history)
    assert (odd["newDevice"], odd["countryMismatch"]) == (True, True)


def test_history_older_than_30_days_does_not_count():
    history = [past(100, 31 * DAY)]
    f = extract_features(tx(100.0, country="RU", device="dev-9"), history)
    assert f["countryMismatch"] is False      # no history inside the window to compare against
    assert f["newDevice"] is True


@pytest.mark.parametrize("seed", [1, 2, 3, 4, 5])
def test_fast_vectorised_version_matches_the_reference(seed):
    rng = random.Random(seed)
    times = sorted(NOW - rng.uniform(0, 45 * DAY) for _ in range(80))
    amounts = [round(rng.uniform(1, 5000), 2) for _ in times]
    countries = [rng.choice(["IN", "IN", "US", "RU"]) for _ in times]
    devices = [rng.choice(["d1", "d2", "d3"]) for _ in times]
    failed = [rng.random() < 0.15 for _ in times]

    fast = account_features(times, amounts, countries, devices, failed)

    for i in range(len(times)):
        history = [{"t": times[j], "amount": amounts[j], "country": countries[j], "device": devices[j], "failed": failed[j]}
                   for j in range(i)]
        ref = extract_features({"t": times[i], "amount": amounts[i], "country": countries[i], "device": devices[i],
                                "failed": failed[i], "merchantCategory": None}, history)
        for key in ("hourOfDay", "dayOfWeek", "txnCount10m", "txnCount1h", "txnCount24h", "failedAttempts1h"):
            assert int(fast[key][i]) == ref[key], (key, i)
        for key in ("newDevice", "countryMismatch"):
            assert bool(fast[key][i]) == ref[key], (key, i)
        assert float(fast["amountToAvgRatio"][i]) == pytest.approx(ref["amountToAvgRatio"], abs=1e-3), i
