# FraudNova Architecture (Phase 1)

## Scope
An educational payment-monitoring simulation. No real money, cards or banking systems.
Only synthetic payment identifiers and masked display values are used.

## Functional requirements
1. Users register, log in and receive a JWT (roles: ADMIN, FRAUD_ANALYST, USER).
2. Users submit payment transactions; each gets a unique transaction ID.
3. Every transaction is analysed asynchronously: configurable rules + ML probability -> risk score -> LOW/MEDIUM/HIGH/CRITICAL -> decision.
4. Transactions end as APPROVED, FLAGGED or BLOCKED.
5. High and critical risk raises a fraud alert and a notification.
6. Analysts investigate alerts (cases, notes, verdicts); admins manage users, rules and thresholds.
7. A dashboard shows transaction and fraud analytics.
8. Advanced: SHAP explanations and a privacy-controlled AI investigation assistant.

## Non-functional requirements
- Database per service; no cross-database access or foreign keys.
- Async communication between transaction, fraud and notification services via Kafka.
- Idempotent event consumers; ML failure must not stop fraud detection (rule-only fallback).
- No hardcoded secrets; no real card data; audit logging for sensitive actions.
- Each service builds and runs independently.

## Service map
| Service | Port | Database |
|---|---|---|
| api-gateway | 8080 | none |
| user-service | 8081 | users_db |
| transaction-service | 8082 | transactions_db |
| fraud-service | 8083 | fraud_db |
| notification-service | 8084 | notifications_db |
| ml-service (Python) | 8000 | model files (`models/`) |
| frontend (Vite dev / nginx in Docker) | 5173 / 3000 | none |
| Kafka UI | 8090 | none |

```mermaid
flowchart LR
    UI[React SPA] --> GW[API Gateway]
    GW --> US[User Service]
    GW --> TS[Transaction Service]
    GW --> FS[Fraud Service]
    GW --> NS[Notification Service]
    TS -- transaction.created --> K{{Kafka}}
    K --> FS
    FS -- fraud.decision --> K
    FS -- fraud.alert --> K
    K --> TS
    K --> NS
    FS --> ML[FastAPI ML Service]
```

## Added in Batches 2 and 3

- **ml-service** (FastAPI): `/predict` (fraud probability), `/explain` (SHAP), `/assistant/explain-case` (advisory narrative), `/model/info`.
  It is optional at runtime: if it is down, fraud-service falls back to rule-only scoring.
- **frontend**: React app that only talks to the gateway (`/api`). In Docker, nginx serves it and proxies `/api`.
- **Explainability**: fraud-service stores the ML feature vector with every assessment (`ml_features`) so the SHAP view and the AI assistant
  describe exactly what the model saw.
- **Docker**: `docker compose --profile app up -d --build` runs everything. Only the gateway (8080) and the web app (3000) are published.
