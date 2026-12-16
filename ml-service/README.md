# FraudNova ML service

Python FastAPI service that returns a **fraud probability** for one transaction's features. The Java fraud-service
combines it with the rule score through a configurable policy; it never decides alone.

Requires **Python 3.11 or newer**.

## Run

```bash
cd ml-service
python -m venv .venv
source .venv/bin/activate            # Windows: .venv\Scripts\activate
pip install -r requirements.txt
uvicorn app.main:app --port 8000
```

Check: `http://localhost:8000/health` and interactive docs at `http://localhost:8000/docs`.
A trained model (`models/model.joblib`) is included, so it works immediately.

## Retrain (about 30 seconds)

```bash
python -m training.train --regenerate                 # new synthetic dataset + new model
python -m training.train --version v1.1.0 --seed 7    # another version / seed
```

Retrain whenever you change `app/feature_engineering.py`, upgrade scikit-learn (a model file only loads in the library
version that saved it; the service logs a warning when they differ) or want a new `modelVersion`.

## Test

```bash
pip install -r requirements-dev.txt
pytest
```

77 tests, about 12 seconds. They train a small real model into a temporary folder, so nothing in `models/` is touched.

## What is where

```
app/
  main.py                 FastAPI app: /predict, /health, /model/info, optional API key
  schemas.py              request/response validation (camelCase JSON <-> snake_case Python)
  predictor.py            loads model.joblib once, returns probability + label
  feature_engineering.py  raw 11 features -> model features (runs inside the pipeline: same code in training and serving)
  config.py               MODEL_DIR, ML_API_KEY (also reads the repo-root .env)
training/
  generate_dataset.py     synthetic accounts and transactions (legitimate noise + 4 fraud patterns)
  history_features.py     Python port of the Java FeatureExtractor, used to build training data
  preprocess.py           load + clean (drops impossible rows, keeps and counts missing values)
  train.py                split by account, cross-validate 2 models, choose threshold, evaluate once, save
  evaluate.py             precision, recall, F1, ROC-AUC, PR-AUC, Brier, confusion matrix, calibration
models/                   model.joblib + metadata.json (shipped, v1.0.0)
tests/                    pytest suite
```

## How the model is built

1. **Data.** No public dataset matches the features the Java service can compute, so `generate_dataset.py` simulates 2,000
   accounts for 60 days (78,825 transactions, 2.9% fraud) and computes features with the same definitions as production.
   Legitimate traffic includes travel, new phones, big purchases, failed-then-retried payments and shopping sprees. Fraud
   has four patterns: takeover bursts, card testing, a big-ticket purchase and a subtle low-signal pattern.
2. **Cleaning.** Rows without id/label, duplicates and impossible values are dropped. Missing feature values are kept and
   imputed (median / `UNKNOWN`) so a transaction with one unknown field is still scored.
3. **Split by account.** 75% / 25%, no account appears in both parts, so the test set measures performance on unseen accounts.
4. **Model selection.** Logistic regression vs histogram gradient boosting, 5-fold grouped cross-validation on the training
   part, selected by PR-AUC (ROC-AUC looks flattering when fraud is rare).
5. **Threshold.** The F1-optimal probability threshold is picked from out-of-fold predictions, never from the test set.
6. **One pipeline, one file.** Feature engineering, imputation, scaling, one-hot encoding and the classifier are a single
   scikit-learn `Pipeline` saved by Joblib, so serving cannot drift from training.

## Shipped model v1.0.0: test-set results

Test set: 19,475 transactions from accounts the model never saw (512 fraud). Algorithm: histogram gradient boosting.

| Metric | Value |
|---|---|
| Precision / Recall / F1 (threshold 0.417) | 0.949 / 0.951 / 0.950 |
| ROC-AUC / PR-AUC | 0.995 / 0.982 |
| Brier score | 0.0019 |
| Confusion matrix | TN 18,937, FP 26, FN 25, TP 487 |

Calibration matters because the Java service multiplies the probability by 100 and blends it into the risk score. In the
0.80-1.00 band the model's mean prediction is 0.986 and the observed fraud rate is 0.981; in the 0.20-0.50 band they are
0.342 and 0.342.

**Read these numbers honestly.** They measure how well the model separates *our simulated* fraud from *our simulated* normal
behaviour. Real fraud is messier and adversaries adapt, so real-world scores would be lower. What the project demonstrates is
the engineering around the model: correct splitting, leakage avoidance, calibration, validation, versioning and fallbacks.

Permutation importance (in `metadata.json`) ranks the raw features; `txnCount1h` is the strongest signal. Correlated features
share importance, so a low value does not mean a feature is useless. SHAP explanations come in Batch 3.

## Security notes

- The service receives only the 11 numeric/boolean features: no names, emails, card data or account ids.
- Set `ML_API_KEY` (same value in the fraud-service environment) to require `X-API-Key`; comparison is constant-time.
- `joblib.load` runs pickle code: only load model files you trained or trust. `MODEL_DIR` is operator-configured, never user input.
- Do not expose port 8000 outside your machine/network; only fraud-service needs it.
- `Dockerfile` is included but not yet built or tested; Docker is verified in Batch 3.
