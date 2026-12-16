"""
Computes the history-based features exactly like the Java FeatureExtractor (fraud-service), in Python.

It is used ONLY to build training data: in production the Java service computes these features and sends them.
Two implementations live here on purpose:
  * extract_features()  - a slow, readable reference that mirrors the Java code line by line
  * account_features()  - a fast vectorised version used to generate large datasets
A test asserts both give identical results, and the unit tests mirror the Java FeatureExtractorTest cases.

Definitions (docs/ML_CONTRACT.md): counts include the current transaction; windows are [t - window, t];
newDevice = device not seen in the last 30 days (true for a first transaction); countryMismatch = the account has
30-day history and the country is not in it; amountToAvgRatio = amount / 30-day average (1.0 without history).
"""
import math

import numpy as np

MIN10, HOUR, DAY, DAYS30 = 600.0, 3600.0, 86400.0, 30 * 86400.0


def _ratio(amount: float, avg: float) -> float:
    if avg <= 0:
        return 1.0
    return math.floor(amount / avg * 10000.0 + 0.5) / 10000.0   # Java: Math.round(x * 10000) / 10000


def _hour_and_weekday(t: float):
    hour = int((t // 3600) % 24)
    weekday = int((t // 86400 + 3) % 7) + 1      # 1970-01-01 was a Thursday (ISO day 4)
    return hour, weekday


def extract_features(tx: dict, history: list) -> dict:
    """Reference implementation. tx/history items: t (epoch seconds), amount, country, device, failed (bool)."""
    t = tx["t"]

    def within(window):
        return [h for h in history if t - window <= h["t"] <= t]

    last30 = within(DAYS30)
    avg = sum(h["amount"] for h in last30) / len(last30) if last30 else 0.0
    hour, weekday = _hour_and_weekday(t)
    device = tx.get("device")
    return {
        "amount": float(tx["amount"]),
        "amountToAvgRatio": _ratio(tx["amount"], avg) if last30 else 1.0,
        "hourOfDay": hour,
        "dayOfWeek": weekday,
        "txnCount10m": len(within(MIN10)) + 1,
        "txnCount1h": len(within(HOUR)) + 1,
        "txnCount24h": len(within(DAY)) + 1,
        "failedAttempts1h": sum(1 for h in within(HOUR) if h["failed"]) + (1 if tx["failed"] else 0),
        "newDevice": device is not None and not any(h.get("device") == device for h in last30),
        "countryMismatch": bool(last30) and not any(h["country"].upper() == tx["country"].upper() for h in last30),
        "merchantCategory": tx.get("merchantCategory"),
    }


def account_features(t, amount, country, device, failed):
    """
    Fast version for ONE account whose transactions are sorted by time (numpy arrays / lists of equal length).
    Returns a dict of numpy arrays, one entry per contract feature (except merchantCategory).
    """
    t = np.asarray(t, dtype=float)
    amount = np.asarray(amount, dtype=float)
    failed_i = np.asarray(failed, dtype=int)
    n = len(t)

    c10, c1h, c24, f1h = (np.ones(n, dtype=int) for _ in range(4))
    ratio = np.ones(n)
    new_device = np.zeros(n, dtype=bool)
    mismatch = np.zeros(n, dtype=bool)
    cum_amount = np.concatenate([[0.0], np.cumsum(amount)])
    cum_failed = np.concatenate([[0], np.cumsum(failed_i)])
    last_device, last_country = {}, {}

    for i in range(n):
        ti = t[i]
        before = t[:i]
        j10 = np.searchsorted(before, ti - MIN10, side="left")
        j1h = np.searchsorted(before, ti - HOUR, side="left")
        j24 = np.searchsorted(before, ti - DAY, side="left")
        j30 = np.searchsorted(before, ti - DAYS30, side="left")
        c10[i] = (i - j10) + 1
        c1h[i] = (i - j1h) + 1
        c24[i] = (i - j24) + 1
        f1h[i] = (cum_failed[i] - cum_failed[j1h]) + failed_i[i]
        n30 = i - j30
        if n30 > 0:
            ratio[i] = _ratio(amount[i], (cum_amount[i] - cum_amount[j30]) / n30)
        d = device[i]
        new_device[i] = d is not None and not (d in last_device and last_device[d] >= ti - DAYS30)
        c = str(country[i]).upper()
        mismatch[i] = n30 > 0 and not (c in last_country and last_country[c] >= ti - DAYS30)
        if d is not None:
            last_device[d] = ti
        last_country[c] = ti

    return {
        "amount": amount,
        "amountToAvgRatio": ratio,
        "hourOfDay": ((t // 3600) % 24).astype(int),
        "dayOfWeek": ((t // 86400).astype(int) + 3) % 7 + 1,
        "txnCount10m": c10, "txnCount1h": c1h, "txnCount24h": c24, "failedAttempts1h": f1h,
        "newDevice": new_device, "countryMismatch": mismatch,
    }
