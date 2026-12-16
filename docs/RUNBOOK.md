# First-run checklist

The whole system has been verified in pieces (see "What has and has not been tested" below), but it has **never been started end to
end** in one place. Use this checklist the first time you run it. Each step says what you should see.

## 0. Prerequisites

JDK 17+, Maven 3.9+, Node 20+, Python 3.11+, Docker Desktop (running). Check with `java -version`, `mvn -v`, `node -v`, `python --version`,
`docker compose version`.

## 1. Configure

```bash
cp .env.example .env          # Windows: copy .env.example .env
```

Edit `.env`: change every password (letters and digits only for the DB ones), set `JWT_SECRET` to a random string of 32+ characters
(`openssl rand -base64 48`, or any long random text), and choose `ADMIN_PASSWORD` / `ANALYST_PASSWORD`. Leave `ML_API_KEY` empty and
`ASSISTANT_PROVIDER=template` for the first run. If MySQL ever ran with other passwords: `docker compose down -v` first.

## 2. Check the code builds and passes its tests (recommended, 5-10 minutes the first time)

```bash
./scripts/test-all.sh        # Windows: .\scripts\test-all.ps1
```

Expected: `All suites passed.` This is the first time the Java code is compiled, so if a Java suite fails, send me the first error.

## 3A. Run everything in Docker (simplest)

```bash
docker compose --profile app up -d --build
docker compose ps                     # wait until everything shows running / healthy (first build takes several minutes)
```

Open **http://localhost:3000** and sign in with `ADMIN_EMAIL` / `ADMIN_PASSWORD` from your `.env`.

## 3B. Or run it from your IDE (best for debugging)

```bash
docker compose up -d                                   # MySQL, Kafka, Kafka UI only
cd ml-service && python -m venv .venv && source .venv/bin/activate && pip install -r requirements.txt && uvicorn app.main:app --port 8000
# new terminals, in this order (user-service first, it creates the admin and analyst accounts):
cd services/user-service && mvn spring-boot:run
cd services/transaction-service && mvn spring-boot:run
cd services/fraud-service && mvn spring-boot:run
cd services/notification-service && mvn spring-boot:run
cd services/api-gateway && mvn spring-boot:run
cd frontend && npm install && npm run dev            # http://localhost:5173
```

## 4. Smoke test (about 10 minutes)

| # | Do this | You should see |
|---|---|---|
| 1 | Open `http://localhost:8080/actuator/health` | `{"status":"UP"}` |
| 2 | Open `http://localhost:8000/health` (IDE mode, or Docker: it is published on localhost) | `"status":"UP"`, `"modelVersion":"v1.0.0"` |
| 3 | Sign in as the admin | You land on **Admin Dashboard** with 8 cards (zeros are fine) |
| 4 | Private window: **Create account**, sign in as that user | You land on **Transaction Dashboard** |
| 5 | As the user: **New payment**, amount `1250`, merchant `Corner Cafe`, submit | Transaction page shows *Analysing...* then **Approved** within ~5 seconds |
| 6 | In a terminal: `python scripts/simulate_traffic.py` (takes 20-45 s) | A table: the normal purchases **APPROVED**; the very large purchase, the takeover and the card-testing payments mostly **FLAGGED** (see note below) |
| 7 | As the admin: **Fraud Alerts** (status Open) | Alerts for the card-testing payments (HIGH risk). Open one |
| 8 | On the investigation page | Risk score ring, matched rules (for example `RAPID_TRANSACTIONS`, `REPEATED_SAME_AMOUNT`, `FAILED_ATTEMPTS`), SHAP bars. "Not available right now" under SHAP means the ML service is unreachable (rules still work) |
| 9 | Click **Generate explanation** | A short briefing, key findings, next steps, `Provider: template`, `Redaction: STANDARD` |
| 10 | **Open investigation case**, add a note, **Mark as fraud** (confirm) | Case closes; after a few seconds the transaction shows **Blocked** and its history has a new entry |
| 11 | **Notification Center** (analyst/admin) | Alert notifications; the bell in the top bar showed a count and drops after you mark them read |
| 12 | **Risk Analytics** | Charts, ML model health (precision about 95%), rules table with Edit (admin) and the decision policy |
| 13 | **User Management** (admin) | The demo user and your accounts; you cannot disable yourself |
| 14 | Postman: import `docs/FraudNova.postman_collection.json`, run folders 1-6 | All tests green. Folder 6 = security checks (401/403/400/404) |

**Note on outcomes.** With the default decision policy the final score blends rules (60%) and the ML probability (40%), and the category
cut-offs are 30 / 60 / 80. One weak signal on its own (for example a single large purchase from a familiar device) is not enough to flag
a payment; combinations are. The exact statuses in step 6 depend on the model and policy, so yours may differ slightly. To make the
system more sensitive, open **Risk Analytics -> Decision policy**, lower "Medium from" to 20 and "High from" to 40, save, and run the
script again: the change applies to the next transaction. If step 7 shows no alerts at all, look at fraud-service's log for
`Assessed TXN-...` lines and at the Transactions list: payments are probably scored but all below the HIGH alert threshold.

Kafka UI at `http://localhost:8090` shows the topics `transaction.created`, `fraud.decision`, `fraud.alert`.

## 5. If something fails, send me

1. The step number and what you saw instead.
2. The relevant log: `docker compose logs <service> --tail 100` (service names: `user-service`, `transaction-service`,
   `fraud-service`, `notification-service`, `api-gateway`, `ml-service`, `frontend`, `mysql`, `kafka`), or the terminal output in IDE mode.
3. For build failures, the **first** error message only (later ones are usually consequences).

Likely first-run issues and fixes:

| Symptom | Fix |
|---|---|
| `Could not resolve placeholder 'JWT_SECRET'` | `.env` missing, or (IDE mode) the service was not started from inside its own `services/<name>` folder |
| `WeakKeyException` | `JWT_SECRET` shorter than 32 characters |
| `Schema-validation: wrong column type ... column [x] in table [y]` | Hibernate is strict about MySQL types. Send me the message; as a temporary workaround set `spring.jpa.hibernate.ddl-auto: none` in that service's `application.yml` |
| `Access denied for user` | DB passwords in `.env` differ from the ones MySQL was created with: `docker compose down -v` then up again |
| Transactions stay *Under analysis* | fraud-service not running or not connected to Kafka: check its log and Kafka UI |
| SHAP / assistant say "not available" | ML service down or `ML_SERVICE_URL` / `ML_API_KEY` mismatch (rules-only scoring continues) |
| Docker build fails downloading dependencies | Network or proxy issue; retry, or use IDE mode |
| `pip` cannot install a pinned version | Use Python 3.11+, or install the latest and run `python -m training.train` |

## What has and has not been tested

| Part | Verified | Not verified |
|---|---|---|
| SQL migrations (V1, V2) | Applied to a real MySQL 8; constraints exercised | V3 (one `ALTER TABLE`) and Flyway running inside Spring |
| Fraud rules, risk policy, feature extraction (Java) | Compiled and run: all unit tests pass | |
| Other Java code (Spring wiring, JPA, Kafka, security, controllers) | Syntax-checked; Mockito unit tests written | **Never compiled or run** (no Maven access where it was built) |
| ML service (Python) | Full test suite, clean-venv install, live HTTP server | The external LLM path against the real API (mocked only) |
| Frontend | 150+ tests, production build | Running against the real backend; Docker image build |
| Docker Compose, Dockerfiles, CI workflow | YAML structure, variable and dependency checks | Never built or run: the CI `docker` job is the first real test |
| Kafka event flow between services | Event classes and consumers unit-tested with JSON samples | An actual broker round trip |
