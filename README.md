<p align="center">
  <img src="docs/banner.svg" alt="FraudNova banner" width="100%"/>
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Java-17-ED8B00?style=for-the-badge&logo=openjdk&logoColor=white" alt="Java 17"/>
  <img src="https://img.shields.io/badge/Spring%20Boot-3.4.5-6DB33F?style=for-the-badge&logo=springboot&logoColor=white" alt="Spring Boot"/>
  <img src="https://img.shields.io/badge/Apache%20Kafka-3.8-231F20?style=for-the-badge&logo=apachekafka&logoColor=white" alt="Kafka"/>
  <img src="https://img.shields.io/badge/MySQL-8.4-4479A1?style=for-the-badge&logo=mysql&logoColor=white" alt="MySQL"/>
  <img src="https://img.shields.io/badge/FastAPI-Python%203.12-009688?style=for-the-badge&logo=fastapi&logoColor=white" alt="FastAPI"/>
  <img src="https://img.shields.io/badge/scikit--learn-ML-F7931E?style=for-the-badge&logo=scikitlearn&logoColor=white" alt="scikit-learn"/>
  <img src="https://img.shields.io/badge/React-18-61DAFB?style=for-the-badge&logo=react&logoColor=black" alt="React"/>
  <img src="https://img.shields.io/badge/Vite-8-646CFF?style=for-the-badge&logo=vite&logoColor=white" alt="Vite"/>
  <img src="https://img.shields.io/badge/Docker-Compose-2496ED?style=for-the-badge&logo=docker&logoColor=white" alt="Docker"/>
</p>

<p align="center">
  <img src="https://img.shields.io/badge/ML%20tests-111%20passing-brightgreen?style=flat-square" alt="ML tests"/>
  <img src="https://img.shields.io/badge/frontend%20tests-151%20passing-brightgreen?style=flat-square" alt="Frontend tests"/>
  <img src="https://img.shields.io/badge/architecture-microservices-7c3aed?style=flat-square" alt="Microservices"/>
  <img src="https://img.shields.io/badge/purpose-educational-f59e0b?style=flat-square" alt="Educational"/>
</p>

<h3 align="center">Submit a payment &rarr; rules + ML score it in seconds &rarr; analysts investigate the risky ones.</h3>

---

## 📑 Table of contents

1. [Overview](#-overview)
2. [Features](#-features)
3. [Architecture](#-architecture)
4. [How it works (step by step)](#-how-it-works)
5. [Tech stack](#-tech-stack)
6. [Project structure](#-project-structure)
7. [Quick start (Docker)](#-quick-start-docker)
8. [Running without Docker](#-running-without-docker-development)
9. [Screenshots](#-screenshots)
10. [Roles and API](#-roles-and-api)
11. [Testing](#-testing)
12. [Troubleshooting](#-troubleshooting)
13. [Deployment](#-deployment)
14. [Limitations and roadmap](#-limitations-and-roadmap)

---

## 🔎 Overview

**FraudNova** is an educational payment-monitoring platform. Customers submit (simulated) payments. Every payment is analysed
**asynchronously** by a configurable **rule engine** and a **machine-learning model**, combined into one **risk score** that
decides whether the payment is **Approved**, **Flagged** or **Blocked**. Risky payments raise **fraud alerts** that analysts
investigate in a dashboard, with **SHAP explanations** showing *why* the model scored a payment the way it did.

> ⚠️ **No real money, cards or banking systems are involved.** Only synthetic identifiers and masked display values are used.

## ✨ Features

| | Feature | Details |
|---|---|---|
| 🔐 | **Authentication & roles** | JWT login, three roles: `USER`, `FRAUD_ANALYST`, `ADMIN` |
| 💳 | **Payments** | Customers create payments, track status history, and see why a status was assigned |
| 📏 | **Rule engine** | Six configurable rules: high amount, high frequency, rapid transactions, repeated same amount, unusual location, failed attempts |
| 🤖 | **ML scoring** | Gradient-boosting model (scikit-learn) returns a fraud probability; combined with the rule score by a configurable policy |
| 🛟 | **Graceful fallback** | If the ML service is down, the system keeps working on rules alone |
| 🧠 | **Explainability** | Per-transaction **SHAP** factors, plus an optional advisory AI investigation briefing |
| 🚨 | **Alerts & cases** | High and critical risk raise an alert; analysts open cases, add notes and set a verdict (Fraud / Legitimate) |
| 🔔 | **Notifications** | Role-targeted and direct notifications driven by Kafka events |
| 📊 | **Analytics** | Dashboards for transactions, alerts, top rules and trends |
| 🛠️ | **Admin tools** | Manage users and roles, tune rule weights and decision thresholds without redeploying |
| 📨 | **Reliable messaging** | Idempotent Kafka consumers, retries, and dead-letter topics |

## 🧩 Architecture

Five Spring Boot microservices (database per service), one Python ML service, a React single-page app and Kafka between them.

```mermaid
flowchart LR
    UI["🖥️ React SPA<br/>(nginx :3000)"] --> GW["🚪 API Gateway<br/>:8080"]
    GW --> US["👤 User Service<br/>:8081"]
    GW --> TS["💳 Transaction Service<br/>:8082"]
    GW --> FS["🕵️ Fraud Service<br/>:8083"]
    GW --> NS["🔔 Notification Service<br/>:8084"]
    TS -- "transaction.created" --> K{{"📨 Apache Kafka"}}
    K -- "transaction.created" --> FS
    FS -- "fraud.decision" --> K
    FS -- "fraud.alert" --> K
    K -- "fraud.decision" --> TS
    K -- "fraud.alert" --> NS
    FS -- "REST /predict /explain" --> ML["🤖 ML Service<br/>FastAPI :8000"]
    US --- DB1[("users_db")]
    TS --- DB2[("transactions_db")]
    FS --- DB3[("fraud_db")]
    NS --- DB4[("notifications_db")]

    classDef web fill:#dbeafe,stroke:#2563eb,color:#1e3a8a
    classDef svc fill:#dcfce7,stroke:#16a34a,color:#14532d
    classDef ml fill:#fef3c7,stroke:#d97706,color:#78350f
    classDef bus fill:#f3e8ff,stroke:#7c3aed,color:#4c1d95
    classDef db fill:#fee2e2,stroke:#dc2626,color:#7f1d1d
    class UI,GW web
    class US,TS,FS,NS svc
    class ML ml
    class K bus
    class DB1,DB2,DB3,DB4 db
```

| Service | Port | Database | Responsibility |
|---|---|---|---|
| `frontend` (nginx) | 3000 | — | React app, proxies `/api` to the gateway |
| `api-gateway` | 8080 | — | Single entry point, JWT check, CORS |
| `user-service` | 8081 | `users_db` | Registration, login, profile, roles, audit log |
| `transaction-service` | 8082 | `transactions_db` | Payments, status history, statistics |
| `fraud-service` | 8083 | `fraud_db` | Rules, scoring, alerts, cases, policy, analytics |
| `notification-service` | 8084 | `notifications_db` | Notifications and read-state |
| `ml-service` (Python) | 8000 | model files | `/predict`, `/explain` (SHAP), `/model/info` |
| `kafka`, `kafka-ui` | 9092, 8090 | — | Event bus and its web console |
| `mysql` | 3307 (host) | 4 databases | One schema per service, no cross-database access |

## 🔄 How it works

```mermaid
sequenceDiagram
    autonumber
    actor C as 👤 Customer
    participant UI as 🖥️ React
    participant GW as 🚪 Gateway
    participant TS as 💳 Transaction Svc
    participant K as 📨 Kafka
    participant FS as 🕵️ Fraud Svc
    participant ML as 🤖 ML Svc
    participant NS as 🔔 Notification Svc
    actor A as 🧑‍💼 Analyst

    C->>UI: New payment (amount, merchant)
    UI->>GW: POST /api/transactions (JWT)
    GW->>TS: forward request
    TS->>TS: save as "Under analysis"
    TS-->>UI: 201 Created (transactionId)
    TS->>K: publish transaction.created
    K->>FS: consume transaction.created
    FS->>FS: run rules, build ML features
    FS->>ML: POST /predict
    ML-->>FS: fraud probability
    FS->>FS: combine scores, pick decision
    FS->>K: publish fraud.decision
    K->>TS: consume, status = Approved / Flagged / Blocked
    opt High or critical risk
        FS->>K: publish fraud.alert
        K->>NS: create notification
        NS-->>A: new alert notification
    end
    A->>UI: open alert, view SHAP, open case
    UI->>GW: PATCH verdict
    GW->>FS: save verdict, update transaction status
```

### The risk-scoring pipeline

```mermaid
flowchart LR
    T["💳 Transaction"] --> R["📏 Rule engine<br/>score 0-100"]
    T --> F["🧮 Feature builder<br/>11 features"] --> M["🤖 ML model<br/>fraud probability"]
    R --> P{"⚖️ Policy<br/>weights + thresholds"}
    M --> P
    P --> L["📈 Final score 0-100"]
    L --> LV["LOW · MEDIUM · HIGH · CRITICAL"]
    LV --> D{"Decision"}
    D -- ALLOW --> OK["✅ Approved"]
    D -- REVIEW --> FL["⚠️ Flagged<br/>(alert if HIGH or above)"]
    D -- BLOCK --> BL["⛔ Blocked + alert"]

    classDef in fill:#dbeafe,stroke:#2563eb,color:#1e3a8a
    classDef calc fill:#fef3c7,stroke:#d97706,color:#78350f
    classDef good fill:#dcfce7,stroke:#16a34a,color:#14532d
    classDef warn fill:#ffedd5,stroke:#ea580c,color:#7c2d12
    classDef bad fill:#fee2e2,stroke:#dc2626,color:#7f1d1d
    class T in
    class R,F,M,P,L,LV,D calc
    class OK good
    class FL warn
    class BL bad
```

1. **Rules** add weighted points when a payment looks suspicious (for example, a very large amount or many payments in 10 minutes).
2. **ML features** (amount vs. the account's average, hour of day, payment counts over 10 min / 1 h / 24 h, failed attempts, new device, country mismatch, merchant category) go to the model, which returns a fraud probability.
3. The **policy** blends both scores (rule weight 0.6 and ML weight 0.4 by default, editable by an admin) into a final score. With the default thresholds, a score from 30 is **MEDIUM** (flagged for review), from 60 **HIGH** and from 80 **CRITICAL** (blocked). An **alert** is raised for HIGH and above.
4. If the ML call fails or times out, the final score uses the **rule score alone**, and the payment history says so.
5. Every assessment stores its ML feature vector, so SHAP and the AI briefing explain **exactly what the model saw**.

## 🧰 Tech stack

| Layer | Technology |
|---|---|
| Backend | Java 17, Spring Boot 3.4.5, Spring Security (JWT), Spring Data JPA, Flyway, Spring Cloud Gateway |
| Messaging | Apache Kafka 3.8 (retries and dead-letter topics) |
| Database | MySQL 8.4, one schema per service |
| ML | Python 3.12, FastAPI, scikit-learn (HistGradientBoosting), SHAP, pandas, NumPy |
| Frontend | React 18, Vite, React Router, Bootstrap 5, Recharts, Axios, Vitest |
| DevOps | Docker, Docker Compose, GitHub Actions CI, Postman collection |

## 📁 Project structure

```text
fraudnova/
├── docker-compose.yml          # whole stack: infra + services + web (profile "app")
├── .env.example                # copy to .env and fill in secrets
├── services/
│   ├── api-gateway/            # Spring Cloud Gateway: routing, JWT filter, CORS
│   ├── user-service/           # auth, users, roles, audit log          (users_db)
│   ├── transaction-service/    # payments, status history, stats        (transactions_db)
│   ├── fraud-service/          # rules, scoring, alerts, cases, policy  (fraud_db)
│   │   └── src/main/java/com/fraudnova/fraud/{ml,policy,service,...}
│   └── notification-service/   # notifications from Kafka events        (notifications_db)
├── ml-service/                 # FastAPI: /predict, /explain, /model/info
│   ├── app/                    # API, feature engineering, SHAP, assistant
│   ├── training/               # dataset generator + training script
│   ├── models/                 # trained model (model.joblib) + metadata
│   └── tests/                  # 111 pytest tests
├── frontend/                   # React SPA (pages, components, API client, tests)
│   └── src/pages/              # Login, dashboards, alerts, investigation, analytics...
├── infra/mysql/init/           # creates the four databases on first start
├── scripts/                    # simulate_traffic.py, test-all.ps1 / .sh
├── docs/                       # API, architecture, Kafka events, database, security, runbook
└── .github/workflows/ci.yml    # CI: Java, ML, frontend, Docker build
```

## 🚀 Quick start (Docker)

**Prerequisites:** [Docker Desktop](https://www.docker.com/products/docker-desktop/) running, about **6 GB free RAM** and **10 GB disk**. Nothing else is needed — Maven, Node and Python run inside the build containers.

**1. Clone and configure**

```bash
git clone https://github.com/<your-username>/fraudnova.git
cd fraudnova
cp .env.example .env          # Windows PowerShell: copy .env.example .env
```

Open `.env` and set at least:

| Variable | What to put |
|---|---|
| `JWT_SECRET` | a long random string (32+ characters), e.g. from `openssl rand -base64 48` |
| `ADMIN_EMAIL`, `ADMIN_PASSWORD` | the administrator account that is created on first start |
| `*_PASSWORD` (database) | letters and digits only |
| `CORS_ALLOWED_ORIGINS` | `http://localhost:3000,http://localhost:5173` |

**2. Build and start everything**

```bash
docker compose --profile app up -d --build
```

The first build takes **5–15 minutes** (it downloads dependencies). Then check:

```bash
docker compose ps                              # everything should become "healthy"
curl http://localhost:8080/actuator/health     # {"status":"UP"}
curl http://localhost:8000/health              # {"status":"UP","modelLoaded":true,...}
```

**3. Open the app**

| URL | What |
|---|---|
| http://localhost:3000 | 🖥️ FraudNova web app |
| http://localhost:8080 | 🚪 API gateway |
| http://localhost:8000/docs | 🤖 ML service API docs (Swagger) |
| http://localhost:8090 | 📨 Kafka UI (topics and messages) |

**4. Try it**

1. Sign in as the admin (`ADMIN_EMAIL` / `ADMIN_PASSWORD` from `.env`).
2. In a private window, click **Create account** and register a customer.
3. As the customer, click **New payment** (for example `1250` at `Corner Cafe`) — it moves from *Under analysis* to **Approved**.
4. Generate fraud traffic: `python scripts/simulate_traffic.py --base-url http://localhost:8080`
5. As admin, open **Fraud Alerts**, inspect the SHAP bars, open a case and mark it as fraud — the payment becomes **Blocked**.

**Stop / reset**

```bash
docker compose --profile app down        # stop, keep data
docker compose --profile app down -v     # stop and wipe all data (also needed after changing DB passwords)
```

## 💻 Running without Docker (development)

```bash
docker compose up -d                                   # only MySQL + Kafka + Kafka UI
cd ml-service && python -m venv .venv && source .venv/bin/activate
pip install -r requirements.txt && uvicorn app.main:app --port 8000
# new terminals, from the project root (each reads ../../.env):
cd services/user-service && mvn spring-boot:run          # start this first
cd services/transaction-service && mvn spring-boot:run
cd services/fraud-service && mvn spring-boot:run
cd services/notification-service && mvn spring-boot:run
cd services/api-gateway && mvn spring-boot:run           # start this last
cd frontend && npm install && npm run dev                # http://localhost:5173
```

## 📸 Screenshots

> Add your own images to `docs/screenshots/` using the file names below and they will appear here.

### Sign-in and customer experience

<table>
  <tr>
    <td align="center"><b>Sign in</b><br/><img src="docs/Sign in Page.png" width="100%" alt="Login"/></td>
    <td align="center"><b>Sign up</b><br/><img src="docs/Sign up Page.png" width="100%" alt="Sign"/></td>
  </tr>
  <tr>
    <td align="center"><b>Customer dashboard</b><br/><img src="docs/Customer Dashboard Page.png" width="100%" alt="Customer dashboard"/></td>
    <td align="center"><b>Customer Notification</b><br/><img src="docs/Customer Notification Page.png" width="100%" alt="Customer dashboard"/></td>
  </tr>
  <tr>
  <td align="center"><b>Customer Profile and Settings</b><br/><img src="docs/Customer Profile and Settings Page.png" width="100%" alt="Customer dashboard"/></td>
  </tr>
  <tr>
    <td align="center"><b>Customer payment</b><br/><img src="docs/Customer Payment Page.png" width="100%" alt="New payment"/></td>
    <td align="center"><b> Customer Transaction details &amp; status history</b><br/><img src="docs/Customer Transaction Page.png" width="100%" alt="Transaction details"/></td>
  </tr>
</table>

### Fraud analyst and admin

<table>
  <tr>
    <td align="center"><b>Admin dashboard</b><br/><img src="docs/Admin Dashboard Page.png" width="100%" alt="Admin dashboard"/></td>
    <td align="center"><b>Fraud alerts</b><br/><img src="docs/Fraud Alerts Page.png" width="100%" alt="Fraud alerts"/></td>
  </tr>
  <tr>
  <td align="center"><b>Admin All Transaction </b><br/><img src="docs/Admin All Transaction Page.png" width="100%" alt="Fraud alerts"/></td>
  </tr>
  <tr>
    <td align="center"><b>Admin Transaction Page</b><br/><img src="docs/Admin Transaction Page.png" width="100%" alt="SHAP explanation"/></td>
    <td align="center"><b>Machine Learning </b><br/><img src="docs/Machine Learning Page.png" width="100%" alt="Investigation"/></td>
  </tr>
  <tr>
    <td align="center"><b>Notification center</b><br/><img src="docs/Admin Notification Page.png" width="100%" alt="Notifications"/></td>
    <td align="center"><b>Risk analytics &amp; policy</b><br/><img src="docs/Risk Analysis Page.png" width="100%" alt="Risk analytics"/></td>
  </tr>
  <tr>
    <td align="center"><b>User management</b><br/><img src="docs/User Management Page.png" width="100%" alt="User management"/></td>
    <td align="center"><b>Kafka UI (event topics)</b><br/><img src="docs/Kafka Page.png" width="100%" alt="Kafka UI"/></td>
  </tr>
</table>

### Everything running in Docker

<p align="center"><img src="docs/Docker Page.png" width="85%" alt="docker compose ps"/></p>

## 👥 Roles and API

| Role | Can do |
|---|---|
| 👤 `USER` | Register, make payments, see own transactions and notifications, edit profile |
| 🕵️ `FRAUD_ANALYST` | Everything a user can, plus view all transactions, alerts, SHAP, cases and analytics |
| 🛡️ `ADMIN` | Everything above, plus manage users and roles, rules, policy and thresholds |

All traffic goes through the gateway at `http://localhost:8080/api`. Main endpoints:

| Area | Examples |
|---|---|
| Auth | `POST /api/auth/register`, `POST /api/auth/login` |
| Transactions | `POST /api/transactions`, `GET /api/transactions/{id}`, `GET /api/transactions/stats` |
| Fraud | `GET /api/fraud/alerts`, `GET /api/fraud/assessments/{id}/explanation`, `POST /api/fraud/cases` |
| Admin | `GET /api/users`, `PUT /api/fraud/policy`, `PUT /api/fraud/rules/{id}` |
| Notifications | `GET /api/notifications`, `PATCH /api/notifications/read-all` |

Full reference: [`docs/API.md`](docs/API.md). Import [`docs/FraudNova.postman_collection.json`](docs/FraudNova.postman_collection.json) into Postman to try the calls.

Other documentation: [Architecture](docs/ARCHITECTURE.md) · [Kafka events](docs/KAFKA_EVENTS.md) · [Database](docs/DATABASE.md) ·
[ML contract](docs/ML_CONTRACT.md) · [Security](docs/SECURITY.md) · [AI assistant](docs/AI_ASSISTANT.md) · [Runbook](docs/RUNBOOK.md)

## ✅ Testing

| Part | Command | Result |
|---|---|---|
| ML service | `cd ml-service && pip install -r requirements.txt -r requirements-dev.txt && pytest -q` | 111 passed |
| Frontend | `cd frontend && npm ci && npm test` | 151 passed |
| Java services | `cd services/<name> && mvn -B verify` | mock-based unit tests per service |
| Whole stack | `docker compose --profile app up -d --build`, then the steps in *Quick start* | manual smoke test |

GitHub Actions (`.github/workflows/ci.yml`) runs the Java, ML and frontend suites and a Docker build on every push.

## 🩺 Troubleshooting

Problems met while running the project for the first time, and their fixes:

| Symptom | Cause and fix |
|---|---|
| `required variable JWT_SECRET is missing` | `.env` does not exist or `JWT_SECRET` is empty. Run `copy .env.example .env` and set it. |
| `ports are not available ... 3306` | A MySQL already runs on your PC. This project publishes MySQL on **3307** instead. |
| Sign-up or payment shows *"You do not have permission"* | The browser address is missing from `CORS_ALLOWED_ORIGINS`. Add `http://localhost:3000`, then `docker compose --profile app up -d`. |
| *"The server took too long to answer"* after recreating the gateway | nginx keeps the old gateway address: `docker compose --profile app restart frontend`. |
| Gateway keeps restarting | Read `docker logs fraudnova-gateway`. Look for the `Description:` and `Action:` lines. |
| `pip` or Maven errors such as `name resolution` or `unexpected EOF` during the build | A network drop. Run the same build again; set a public DNS (8.8.8.8) in Docker Desktop if it repeats. |
| Payment history says *"ML service unavailable; rule score used alone"* | The ML call failed once (for example, right after startup). Later payments should show an ML probability. |

## 🌐 Deployment

See [`docs/DEPLOYMENT.md`](docs/DEPLOYMENT.md) for sharing a live link for free (Cloudflare tunnel) or hosting the whole stack on a free cloud VM.

## 🧭 Limitations and roadmap

- Educational simulation: the ML model is trained on a **synthetic** dataset, so its scores are not a real-world benchmark.
- No rate limiting on login or the gateway yet, and no token revocation (logout does not invalidate a token).
- The stack is served over plain HTTP; put a TLS reverse proxy in front of it for any public deployment.
- Planned: Testcontainers integration tests (MySQL + Kafka), HTTPS by default, rate limiting, and a real-data model pipeline.

---

<p align="center">Built with ☕ Java, 🐍 Python and ⚛️ React &mdash; made for learning how real-time fraud detection works.</p>
