"""
Synthetic transaction generator.

There is no public dataset whose columns match what the Java service can compute at runtime (the popular Kaggle
credit-card file has anonymised PCA columns), so we simulate accounts and transactions ourselves and then compute
the features with the SAME definitions as production (training/history_features.py).

Legitimate behaviour includes realistic noise so the problem is not trivial: normal accounts occasionally buy
expensive items, travel abroad, change phones, retry failed payments and go on shopping sprees. Fraud comes in four
patterns: account-takeover bursts, card testing, a single big-ticket purchase and a subtle low-signal pattern
(some of which look almost normal; no model can catch those, exactly as in real life).

    python -m training.generate_dataset --accounts 2000 --days 60 --seed 42
"""
import argparse
from datetime import datetime, timezone
from pathlib import Path

import numpy as np
import pandas as pd

from training.history_features import account_features

HOME_COUNTRIES = ["IN", "US", "GB", "SG", "AE", "DE"]
HOME_P = [0.80, 0.06, 0.04, 0.04, 0.03, 0.03]
FOREIGN_COUNTRIES = ["US", "GB", "SG", "AE", "DE", "RU", "NG", "BR", "CN", "IN"]

LEGIT_CATEGORIES = ["GROCERY", "FOOD", "RETAIL", "FUEL", "PHARMACY", "ENTERTAINMENT", "TRAVEL",
                    "ELECTRONICS", "JEWELRY", "GIFT_CARDS"]
LEGIT_P = [0.25, 0.20, 0.15, 0.08, 0.06, 0.08, 0.06, 0.08, 0.02, 0.02]
RISKY_CATEGORIES = ["ELECTRONICS", "JEWELRY", "GIFT_CARDS", "RETAIL"]
RISKY_P = [0.35, 0.25, 0.25, 0.15]

# Legitimate activity peaks in daytime and evening.
HOUR_WEIGHTS = np.array([1, 1, 1, 1, 1, 2, 4, 6, 8, 9, 9, 9, 9, 9, 9, 9, 9, 9, 9, 9, 8, 6, 4, 2], dtype=float)
HOUR_P = HOUR_WEIGHTS / HOUR_WEIGHTS.sum()


def _foreign(rng, home):
    choices = [c for c in FOREIGN_COUNTRIES if c != home]
    return str(rng.choice(choices))


def _at_hour(rng, day_start, hours):
    """A timestamp inside one of the given hours of the day starting at day_start."""
    return day_start + float(rng.choice(hours)) * 3600 + float(rng.uniform(0, 3600))


def _legit_transactions(rng, a, home, mu, sigma, devices, days, start_ts):
    txns = []     # (t, amount, country, device, status, category, fraud)
    n = int(rng.poisson(rng.gamma(2.0, 0.3) * days))
    day = rng.integers(0, days, n)
    hours = rng.choice(24, size=n, p=HOUR_P)
    new_device_counter = 0

    trip = None
    if rng.random() < 0.06:                     # a legitimate trip abroad
        d0 = int(rng.integers(5, max(6, days - 8)))
        trip = (start_ts + d0 * 86400, start_ts + (d0 + int(rng.integers(2, 8))) * 86400, _foreign(rng, home))

    current_device = None
    for k in range(n):
        t = start_ts + float(day[k]) * 86400 + float(hours[k]) * 3600 + float(rng.uniform(0, 3600))
        amount = float(np.round(max(1.0, rng.lognormal(mu, sigma)), 2))
        if rng.random() < 0.01:
            amount = float(np.round(amount * rng.uniform(10, 40), 2))          # occasional big purchase
        if rng.random() < 0.03:                                                # new phone
            new_device_counter += 1
            current_device = f"dev-{a:06d}-n{new_device_counter}"
        if current_device and rng.random() < 0.7:
            device = current_device
        else:
            device = devices[0] if rng.random() < 0.85 else str(rng.choice(devices))
        country = trip[2] if trip and trip[0] <= t <= trip[1] else home
        category = str(rng.choice(LEGIT_CATEGORIES, p=LEGIT_P))
        failed = rng.random() < 0.03
        txns.append((t, amount, country, device, "FAILED" if failed else "SUCCESS", category, 0))
        if failed and rng.random() < 0.8:                                      # customer retries and succeeds
            txns.append((t + float(rng.uniform(60, 180)), amount, country, device, "SUCCESS", category, 0))

    if rng.random() < 0.15:                                                    # shopping spree (legit burst)
        t0 = _at_hour(rng, start_ts + float(rng.integers(0, days)) * 86400, list(range(10, 20)))
        for k in range(int(rng.integers(3, 7))):
            amount = float(np.round(np.exp(mu) * rng.uniform(0.5, 3.0), 2))
            txns.append((t0 + k * float(rng.uniform(120, 360)), amount, home, devices[0], "SUCCESS",
                         str(rng.choice(["RETAIL", "ELECTRONICS", "FOOD"])), 0))
    return txns


def _fraud_episode(rng, kind, t0, a, ep, home, mu, devices):
    """Returns the fraudulent transactions of one episode."""
    base = float(np.exp(mu))
    new_dev = f"dev-{a:06d}-x{ep}"
    out = []
    if kind == "takeover":
        country = _foreign(rng, home) if rng.random() < 0.7 else home
        t = t0
        for k in range(int(rng.integers(3, 11))):
            failed = rng.random() < 0.35 and k < 4
            out.append((t, float(np.round(base * rng.uniform(3, 15), 2)), country, new_dev,
                        "FAILED" if failed else "SUCCESS", str(rng.choice(RISKY_CATEGORIES, p=RISKY_P)), 1))
            t += float(rng.uniform(60, 900))
    elif kind == "card_testing":
        amount = float(np.round(rng.uniform(1, 60), 2))
        country = home if rng.random() < 0.6 else _foreign(rng, home)
        t = t0
        for _ in range(int(rng.integers(6, 21))):
            out.append((t, amount, country, new_dev, "FAILED" if rng.random() < 0.6 else "SUCCESS",
                        str(rng.choice(["RETAIL", "GIFT_CARDS"])), 1))
            t += float(rng.uniform(20, 180))
    elif kind == "big_ticket":
        device = new_dev if rng.random() < 0.8 else devices[0]
        country = _foreign(rng, home) if rng.random() < 0.5 else home
        out.append((t0, float(np.round(base * rng.uniform(20, 80), 2)), country, device, "SUCCESS",
                    str(rng.choice(["ELECTRONICS", "JEWELRY"])), 1))
    else:   # subtle: low signal, sometimes indistinguishable from normal behaviour
        ordinary = rng.random() < 0.25
        t = t0
        for _ in range(int(rng.integers(1, 4))):
            factor = rng.uniform(0.5, 2.0) if ordinary else rng.uniform(2, 5)
            device = devices[0] if (ordinary or rng.random() > 0.6) else new_dev
            category = str(rng.choice(LEGIT_CATEGORIES)) if ordinary else str(rng.choice(RISKY_CATEGORIES, p=RISKY_P))
            out.append((t, float(np.round(base * factor, 2)), home, device, "SUCCESS", category, 1))
            t += float(rng.uniform(300, 3600))
    return out


def generate_transactions(n_accounts=2000, days=60, seed=42, compromised_rate=0.10,
                          missing_rate=0.004, start="2026-01-01") -> pd.DataFrame:
    rng = np.random.default_rng(seed)
    start_ts = datetime.fromisoformat(start).replace(tzinfo=timezone.utc).timestamp()
    kinds = ["takeover", "card_testing", "big_ticket", "subtle"]
    kind_p = [0.50, 0.20, 0.15, 0.15]
    records = []
    counter = 0

    for a in range(n_accounts):
        home = str(rng.choice(HOME_COUNTRIES, p=HOME_P))
        mu = float(rng.normal(6.6, 0.6))
        devices = [f"dev-{a:06d}-{k}" for k in range(int(rng.integers(1, 4)))]
        txns = _legit_transactions(rng, a, home, mu, 0.7, devices, days, start_ts)

        if rng.random() < compromised_rate:
            for ep in range(int(rng.integers(1, 4))):
                kind = str(rng.choice(kinds, p=kind_p))
                day_start = start_ts + float(rng.integers(10, days)) * 86400
                hours = [0, 1, 2, 3, 4, 5] if rng.random() < 0.6 else list(range(24))
                txns += _fraud_episode(rng, kind, _at_hour(rng, day_start, hours), a, ep, home, mu, devices)

        if not txns:
            continue
        txns.sort(key=lambda x: x[0])
        feats = account_features([x[0] for x in txns], [x[1] for x in txns], [x[2] for x in txns],
                                 [x[3] for x in txns], [x[4] == "FAILED" for x in txns])
        for i, x in enumerate(txns):
            counter += 1
            records.append({
                "transactionId": f"TXN-S-{counter:08d}",
                "accountId": f"ACC-{a:06d}",
                "occurredAt": datetime.fromtimestamp(x[0], tz=timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ"),
                "amount": float(feats["amount"][i]),
                "amountToAvgRatio": float(feats["amountToAvgRatio"][i]),
                "hourOfDay": int(feats["hourOfDay"][i]),
                "dayOfWeek": int(feats["dayOfWeek"][i]),
                "txnCount10m": int(feats["txnCount10m"][i]),
                "txnCount1h": int(feats["txnCount1h"][i]),
                "txnCount24h": int(feats["txnCount24h"][i]),
                "failedAttempts1h": int(feats["failedAttempts1h"][i]),
                "newDevice": bool(feats["newDevice"][i]),
                "countryMismatch": bool(feats["countryMismatch"][i]),
                "merchantCategory": x[5],
                "isFraud": int(x[6]),
            })

    df = pd.DataFrame.from_records(records)
    if missing_rate > 0:   # simulate dirty data so the cleaning step has something real to do
        for column in ("amountToAvgRatio", "merchantCategory", "newDevice"):
            mask = rng.random(len(df)) < missing_rate
            df[column] = df[column].astype("object")
            df.loc[mask, column] = None
    return df


def main():
    parser = argparse.ArgumentParser(description="Generate the synthetic FraudNova transaction dataset")
    parser.add_argument("--accounts", type=int, default=2000)
    parser.add_argument("--days", type=int, default=60)
    parser.add_argument("--seed", type=int, default=42)
    parser.add_argument("--output", default="data/transactions.csv")
    args = parser.parse_args()
    df = generate_transactions(args.accounts, args.days, args.seed)
    Path(args.output).parent.mkdir(parents=True, exist_ok=True)
    df.to_csv(args.output, index=False)
    print(f"Wrote {len(df):,} rows ({df['isFraud'].mean():.2%} fraud) to {args.output}")


if __name__ == "__main__":
    main()
