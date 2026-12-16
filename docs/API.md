# FraudNova API

Base URL (gateway): `http://localhost:8080`. Send `Authorization: Bearer <token>` on everything except login/register.
Errors always look like:

```json
{ "timestamp": "...", "status": 400, "error": "Bad Request", "message": "Validation failed", "path": "/api/transactions",
  "fieldErrors": { "amount": "Amount must be at least 0.01" } }
```

Paged results: `{ "content": [...], "page": 0, "size": 20, "totalElements": 57, "totalPages": 3 }`

| Method | Path | Roles | Notes |
|---|---|---|---|
| POST | /api/auth/register | public | creates a USER |
| POST | /api/auth/login | public | returns `accessToken`, `tokenType`, `expiresInSeconds`, `user` |
| GET, PUT | /api/users/me | any | profile |
| PUT | /api/users/me/password | any | body `{"currentPassword","newPassword"}`; 204. Wrong current password is 400 (not 401) |
| GET | /api/users?q=&page=&size= | ADMIN | |
| PATCH | /api/users/{id}/roles | ADMIN | body `{"roles":["USER","FRAUD_ANALYST"]}` |
| PATCH | /api/users/{id}/status | ADMIN | body `{"enabled":false}` |
| POST | /api/transactions | USER, ADMIN | account comes from the token |
| GET | /api/transactions?status=&q=&from=&to=&page=&size= | any | USER sees own, staff see all |
| GET | /api/transactions/{transactionId} | owner or staff | includes status history |
| GET | /api/transactions/stats | ADMIN, FRAUD_ANALYST | |
| GET | /api/fraud/assessments/{transactionId} | ADMIN, FRAUD_ANALYST | rule matches, ML, explanation, `alertId` / `alertStatus` (null when no alert) |
| GET | /api/fraud/assessments/{transactionId}/explanation | ADMIN, FRAUD_ANALYST | SHAP factors (log-odds). 503 when the ML service is down |
| POST | /api/fraud/assessments/{transactionId}/assistant | ADMIN, FRAUD_ANALYST | AI briefing, advisory only, audited. 503 when unavailable or disabled |
| GET | /api/fraud/model | ADMIN, FRAUD_ANALYST | ML model version, metrics, training summary (503 when ML is down) |
| GET | /api/fraud/alerts?status=&severity=&page=&size= | ADMIN, FRAUD_ANALYST | |
| GET | /api/fraud/alerts/{id} | ADMIN, FRAUD_ANALYST | |
| PATCH | /api/fraud/alerts/{id}/status | ADMIN, FRAUD_ANALYST | |
| POST | /api/fraud/cases | ADMIN, FRAUD_ANALYST | body `{"alertId":5}` |
| GET | /api/fraud/cases?verdict=&mine=&page=&size= | ADMIN, FRAUD_ANALYST | |
| GET | /api/fraud/cases/{id} | ADMIN, FRAUD_ANALYST | |
| GET | /api/fraud/cases/by-alert/{alertId} | ADMIN, FRAUD_ANALYST | 404 when no case has been opened yet |
| POST | /api/fraud/cases/{id}/notes | ADMIN, FRAUD_ANALYST | body `{"note":"..."}` |
| PATCH | /api/fraud/cases/{id}/verdict | ADMIN, FRAUD_ANALYST | body `{"verdict":"FRAUD","note":"..."}` |
| GET | /api/fraud/rules | ADMIN, FRAUD_ANALYST | |
| PUT | /api/fraud/rules/{id} | ADMIN | `{"weight":25,"enabled":true,"parameters":{"amountThreshold":40000}}` |
| GET | /api/fraud/policy | ADMIN, FRAUD_ANALYST | |
| PUT | /api/fraud/policy | ADMIN | weights, thresholds, decision mapping, ML on/off |
| GET | /api/fraud/analytics/summary | ADMIN, FRAUD_ANALYST | counts, daily series, top rules |
| GET | /api/notifications?unreadOnly=&page=&size= | any | role-targeted + direct |
| GET | /api/notifications/unread-count | any | |
| PATCH | /api/notifications/{id}/read, /api/notifications/read-all | any | |

## Example: create a transaction

```
POST /api/transactions
{ "amount": 95000.00, "merchantName": "Gadget Palace", "merchantCategory": "ELECTRONICS", "country": "IN",
  "city": "Bengaluru", "deviceId": "dev-1", "channel": "WEB", "instrumentLast4": "4821", "paymentStatus": "SUCCESS" }
```
Response 201: the transaction with `"status": "UNDER_ANALYSIS"`. A few seconds later `GET /api/transactions/{id}`
shows APPROVED, FLAGGED or BLOCKED and a status history.
