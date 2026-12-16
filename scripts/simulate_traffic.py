#!/usr/bin/env python3
"""
Creates a realistic story of payment activity through the gateway so you can watch FraudNova score it.
Standard library only (no pip install). Needs the gateway, user, transaction, fraud and notification services running.

    python scripts/simulate_traffic.py
    python scripts/simulate_traffic.py --base-url http://localhost:8080

It registers a throw-away user (random password, printed at the end) and sends, in chronological order with back-dated
`occurredAt` times so the fraud engine sees proper history:

  history        6 ordinary purchases over the last 9 days (known device, India)
  S1             a normal purchase                             -> usually APPROVED
  S2             a very large purchase on the known device     -> one rule fires, usually FLAGGED for review
  S3 takeover    4 large payments from a new device in Russia  -> several signals, usually FLAGGED
  S4 card test   7 identical 49.00 payments, most failing      -> velocity + repeats + failures: HIGH risk alerts
  S5             a normal purchase right afterwards            -> usually APPROVED

The outcomes depend on the decision policy (Risk Analytics -> Decision policy), so yours may differ: that is the point
of a configurable policy. With the default settings a single weak signal is approved on purpose.
"""
import argparse
import json
import secrets
import sys
import time
import urllib.error
import urllib.request
from datetime import datetime, timezone

MIN, HOUR, DAY = 60, 3600, 86400


def call(base, method, path, body=None, token=None):
    data = json.dumps(body).encode() if body is not None else None
    req = urllib.request.Request(base + path, data=data, method=method)
    req.add_header("Content-Type", "application/json")
    if token:
        req.add_header("Authorization", "Bearer " + token)
    try:
        with urllib.request.urlopen(req, timeout=15) as resp:
            return resp.status, json.loads(resp.read() or b"{}")
    except urllib.error.HTTPError as e:
        raw = e.read()
        try:
            return e.code, json.loads(raw)
        except ValueError:
            return e.code, {"message": raw.decode(errors="replace")}
    except urllib.error.URLError as e:
        sys.exit(f"Cannot reach {base}: {e.reason}. Are the gateway and services running?")


def iso(ts):
    return datetime.fromtimestamp(ts, tz=timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ")


def build_story(now):
    """Returns payments sorted oldest first. Each is (label, seconds_ago, payload-fields)."""
    home = dict(country="IN", city="Bengaluru", deviceId="dev-home")
    story = []

    def add(label, ago, amount, category, payment="SUCCESS", **over):
        story.append((label, ago, {"amount": amount, "merchantCategory": category, "paymentStatus": payment,
                                   "merchantName": over.pop("merchant", category.title()), **{**home, **over}}))

    for days, amount, category in [(9, 800, "GROCERY"), (7, 1500, "FOOD"), (6, 450, "PHARMACY"), (4, 2200, "RETAIL"), (3, 1100, "GROCERY"), (1, 950, "FOOD")]:
        add("history", days * DAY, amount, category)
    add("S1 normal purchase", 3 * HOUR, 1300, "GROCERY", merchant="Big Bazaar")
    add("S2 very large purchase", 150 * MIN, 95000, "ELECTRONICS", merchant="Gadget Palace")
    for k, (amount, payment) in enumerate([(48000, "FAILED"), (52000, "SUCCESS"), (61000, "SUCCESS"), (47000, "SUCCESS")], 1):
        add(f"S3 takeover #{k}", 40 * MIN - (k - 1) * 4 * MIN, amount, "ELECTRONICS", payment, merchant="Gadget Palace",
            country="RU", city="Moscow", deviceId="dev-takeover")
    for k in range(7):
        add(f"S4 card testing #{k + 1}", 25 * MIN - k * 40, 49.00, "GIFT_CARDS", "FAILED" if k < 5 else "SUCCESS",
            merchant="Gift Hub", deviceId="dev-cardtest")
    add("S5 normal purchase", 5 * MIN, 700, "FOOD", merchant="Corner Cafe")
    story.sort(key=lambda item: -item[1])
    return story


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--base-url", default="http://localhost:8080")
    parser.add_argument("--wait", type=int, default=45, help="maximum seconds to wait for fraud analysis")
    args = parser.parse_args()
    base = args.base_url.rstrip("/")

    email = f"demo-{secrets.token_hex(3)}@fraudnova.local"
    password = secrets.token_urlsafe(10) + "a1"
    status, resp = call(base, "POST", "/api/auth/register", {"email": email, "password": password, "fullName": "Simulated User"})
    if status != 201:
        sys.exit(f"Registration failed ({status}): {resp.get('message')}")
    status, auth = call(base, "POST", "/api/auth/login", {"email": email, "password": password})
    if status != 200:
        sys.exit(f"Login failed ({status}): {auth.get('message')}")
    token = auth["accessToken"]

    now = time.time() - 30      # a little in the past: occurredAt must not be in the future
    sent = []
    for label, ago, fields in build_story(now):
        body = {**fields, "channel": "WEB", "instrumentLast4": "4821", "occurredAt": iso(now - ago)}
        code, resp = call(base, "POST", "/api/transactions", body, token)
        if code != 201:
            sys.exit(f"{label}: HTTP {code} {resp.get('message')} {resp.get('fieldErrors', '')}")
        sent.append((label, resp["transactionId"], fields["amount"]))
    print(f"Sent {len(sent)} payments for {email}. Waiting for Kafka and fraud analysis ...")

    deadline = time.time() + args.wait
    final = {}
    while time.time() < deadline:
        for label, txn_id, amount in sent:
            if final.get(txn_id) in (None, "UNDER_ANALYSIS"):
                code, txn = call(base, "GET", "/api/transactions/" + txn_id, token=token)
                final[txn_id] = txn.get("status", f"HTTP {code}")
        if all(final.get(t) not in (None, "UNDER_ANALYSIS") for _, t, _ in sent):
            break
        time.sleep(2)

    print(f"\n{'scenario':<26}{'transaction':<44}{'amount':>10}  status")
    history = [s for s in sent if s[0] == "history"]
    print(f"{'history (6 payments)':<26}{'-':<44}{'':>10}  " + ", ".join(sorted({final.get(t, '?') for _, t, _ in history})))
    for label, txn_id, amount in sent:
        if label != "history":
            print(f"{label:<26}{txn_id:<44}{amount:>10.2f}  {final.get(txn_id, '?')}")
    counts = {}
    for status_ in final.values():
        counts[status_] = counts.get(status_, 0) + 1
    print("\nTotals:", ", ".join(f"{k}: {v}" for k, v in sorted(counts.items())))
    if counts.get("UNDER_ANALYSIS"):
        print("Some payments are still UNDER_ANALYSIS: check that fraud-service is running and connected to Kafka.")
    print(f"\nDemo user: {email}   password: {password}")
    print("Sign in as the admin or analyst (from your .env) and open Fraud Alerts, or use the Postman collection.")


if __name__ == "__main__":
    main()
