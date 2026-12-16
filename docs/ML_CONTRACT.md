# ML service contract (implemented in Batch 2)

The Java fraud-service calls this API for every transaction. If the ML service is down, slow, returns an error or an
invalid probability, fraud-service silently falls back to rule-only scoring, so ML is an **optional signal**.

`POST {ML_SERVICE_URL}/predict` (default `http://localhost:8000`), JSON, camelCase field names:

```json
{
  "amount": 90000.0,
  "amountToAvgRatio": 12.4,
  "hourOfDay": 3,
  "dayOfWeek": 5,
  "txnCount10m": 6,
  "txnCount1h": 7,
  "txnCount24h": 9,
  "failedAttempts1h": 3,
  "newDevice": true,
  "countryMismatch": true,
  "merchantCategory": "ELECTRONICS"
}
```

Response `200` (camelCase, exactly these three fields):

```json
{ "fraudProbability": 0.99937, "predictionLabel": "FRAUD", "modelVersion": "v1.0.0" }
```

`predictionLabel` is `FRAUD` when `fraudProbability >= threshold` (threshold chosen on out-of-fold training data and
stored in `GET /model/info`), otherwise `LEGITIMATE`. The Java service uses the **probability**, not the label.

## Other endpoints

| Endpoint | Purpose |
|---|---|
| `GET /health` | `200 {"status":"UP","modelLoaded":true,"modelVersion":"..."}`, or `503 {"status":"DEGRADED",...}` when no model is loaded. Always public. |
| `GET /model/info` | version, algorithm, threshold, test metrics, calibration, feature importance, dataset summary, library versions |
| `POST /explain` | same body as `/predict`; returns SHAP: `baseValue`, `baseProbability`, `logOdds`, `probability`, `unit`, `modelVersion`, `factors[{feature, value, contribution, direction, impactPercent}]`. Contributions are in log-odds and add up exactly: `baseValue + sum(contribution) = logOdds`. 501 if the model type has no explainer |
| `POST /assistant/explain-case` | advisory briefing; see [AI_ASSISTANT.md](AI_ASSISTANT.md). Body: `transactionId, accountId, features{...}, ruleScore, ruleMatches[{ruleCode, points, detail}], finalScore, riskCategory, decision, mlProbability` |

## Authentication (optional)

If `ML_API_KEY` is set on the ML service, `/predict` and `/model/info` require the header `X-API-Key: <key>` (otherwise `401`).
fraud-service sends that header automatically when it has the same `ML_API_KEY` configured. Leave both empty for local development.

## Validation (HTTP 422 when violated)

| Field | Rule |
|---|---|
| amount | number, 0 to 1e12 |
| amountToAvgRatio | number, 0 to 1e9 |
| hourOfDay | integer 0-23 |
| dayOfWeek | integer 1-7 (ISO, 1 = Monday) |
| txnCount10m / txnCount1h / txnCount24h | integer >= 1, and `10m <= 1h <= 24h` (windows are nested) |
| failedAttempts1h | integer >= 0 and `<= txnCount1h` |
| newDevice, countryMismatch | real JSON booleans (not strings or numbers) |
| merchantCategory | optional string, at most 40 characters; unknown values are handled |

Unknown extra fields are ignored. Missing required fields give `422` naming the field.

## Feature definitions (training data uses exactly these)

| Feature | Definition |
|---|---|
| amount | transaction amount |
| amountToAvgRatio | amount / average amount of the account's last 30 days; 1.0 when there is no history |
| hourOfDay, dayOfWeek | UTC hour 0-23; ISO day 1 (Mon) - 7 (Sun) |
| txnCount10m / 1h / 24h | transactions in the window, **including** the current one |
| failedAttempts1h | FAILED payments in the last hour, including the current one if it failed |
| newDevice | device id not seen in the last 30 days (true for an account's first transaction) |
| countryMismatch | account has 30-day history and the country is not among it (false with no history) |
| merchantCategory | upper-case string, e.g. GROCERY, ELECTRONICS, RETAIL |

## How the contract is protected

- `ml-service/tests/test_contract_parity.py` reads the Java records (`MlFeatures`, `MlPrediction`) and fails if their field
  names differ from the Python schema.
- `ml-service/tests/test_api.py` posts the first JSON block of this document to `/predict`, so this document cannot drift.
- `ml-service/tests/test_history_features.py` mirrors the Java `FeatureExtractorTest` cases for the training-data port.
