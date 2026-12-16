# Kafka topics and events

All messages are JSON strings (UTF-8) inside this envelope. Each service keeps its own copy of the payload classes;
the JSON is the contract (no shared library between services).

```json
{ "eventId": "uuid", "eventType": "TransactionCreated", "occurredAt": "2026-11-20T10:15:30Z", "version": 1, "payload": { } }
```

| Topic | Key | Producer | Consumer (group) | Partitions |
|---|---|---|---|---|
| `transaction.created` | accountId | transaction-service | fraud-service (`fraud-service`) | 3 |
| `fraud.decision` | transactionId | fraud-service | transaction-service (`transaction-service`) | 3 |
| `fraud.alert` | transactionId | fraud-service | notification-service (`notification-service`) | 3 |
| `transaction.created.DLT`, `fraud.decision.DLT`, `fraud.alert.DLT` | - | Spring (after 3 failed retries) | manual inspection | 1 |

## Payloads

**TransactionCreated**: `transactionId, accountId, amount, currency, merchantCategory, country, city, deviceId, channel, paymentStatus, occurredAt`

**FraudDecision**: `transactionId, finalScore, riskCategory, decision (ALLOW|REVIEW|BLOCK), mlAvailable, reason`.
Published after every assessment and again when an analyst closes a case (FRAUD -> BLOCK, LEGITIMATE -> ALLOW).
transaction-service maps ALLOW -> APPROVED, REVIEW -> FLAGGED, BLOCK -> BLOCKED.

**FraudAlertRaised**: `alertId, transactionId, accountId, severity, finalScore, riskCategory, decision, summary`

## Flow

1. `POST /api/transactions` saves the row (UNDER_ANALYSIS) and, after the DB commit, publishes `TransactionCreated`.
2. fraud-service stores the activity, runs the rules, asks the ML service, applies the policy, saves the assessment,
   then publishes `FraudDecision` (+ `FraudAlertRaised` for HIGH/CRITICAL).
3. transaction-service applies the decision; notification-service stores notifications.

## Reliability

- **At-least-once delivery -> idempotent consumers.** Unique keys: `transaction_id` (account_activity, fraud_assessments),
  `source_event_id` (notifications). A duplicate `TransactionCreated` re-publishes the stored decision.
- **Publish after commit.** Events are sent only when the database transaction commits.
- **Lost publish.** If the commit succeeds but Kafka is down, transaction-service re-announces transactions still
  UNDER_ANALYSIS after `app.republish.min-age-minutes` (default 2), checked every 5 minutes.
- **Poison messages.** 3 retries, 1 second apart, then `<topic>.DLT`. Invalid JSON is never retried.
- **Ordering.** `transaction.created` is keyed by account, so one account's events are processed in order.
- Not implemented yet: a transactional outbox table (the stronger fix for lost publishes).
