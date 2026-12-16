import json
import re
from pathlib import Path

import pytest
from fastapi.testclient import TestClient

from app.main import create_app
from tests.conftest import FRAUD, LEGIT

CONTRACT_DOC = Path(__file__).resolve().parents[2] / "docs" / "ML_CONTRACT.md"


def test_health_reports_the_loaded_model(client):
    r = client.get("/health")
    assert r.status_code == 200
    assert r.json() == {"status": "UP", "modelLoaded": True, "modelVersion": "v-test"}


def test_predict_returns_exactly_the_contract_fields(client):
    r = client.post("/predict", json=LEGIT)
    assert r.status_code == 200
    body = r.json()
    assert set(body) == {"fraudProbability", "predictionLabel", "modelVersion"}
    assert body["modelVersion"] == "v-test"
    assert 0.0 <= body["fraudProbability"] <= 1.0
    assert body["predictionLabel"] in ("FRAUD", "LEGITIMATE")


def test_fraud_scores_far_higher_than_legitimate(client):
    fraud = client.post("/predict", json=FRAUD).json()
    legit = client.post("/predict", json=LEGIT).json()
    assert fraud["predictionLabel"] == "FRAUD" and fraud["fraudProbability"] > 0.5
    assert legit["predictionLabel"] == "LEGITIMATE" and legit["fraudProbability"] < 0.2
    assert fraud["fraudProbability"] > legit["fraudProbability"]


def test_example_request_in_the_contract_document_is_valid(client):
    """If someone edits docs/ML_CONTRACT.md or the schema and they drift apart, this fails."""
    text = CONTRACT_DOC.read_text()
    first_json_block = re.search(r"```json\n(.*?)```", text, re.S).group(1)
    r = client.post("/predict", json=json.loads(first_json_block))
    assert r.status_code == 200, r.text


def test_merchant_category_is_optional(client):
    without = {k: v for k, v in LEGIT.items() if k != "merchantCategory"}
    assert client.post("/predict", json=without).status_code == 200
    assert client.post("/predict", json=dict(LEGIT, merchantCategory=None)).status_code == 200


def test_unknown_extra_fields_are_ignored(client):
    assert client.post("/predict", json=dict(LEGIT, somethingNew=123)).status_code == 200


@pytest.mark.parametrize("override", [
    {"hourOfDay": 24}, {"hourOfDay": -1}, {"dayOfWeek": 0}, {"dayOfWeek": 8},
    {"amount": -1}, {"amount": "abc"}, {"amountToAvgRatio": -0.5},
    {"txnCount10m": 0}, {"failedAttempts1h": -1},
    {"newDevice": "maybe"}, {"countryMismatch": 5}, {"merchantCategory": "X" * 41},
    {"txnCount10m": 5, "txnCount1h": 3},                      # windows are nested: 10m cannot exceed 1h
    {"txnCount1h": 2, "txnCount24h": 1},
    {"failedAttempts1h": 9, "txnCount1h": 2},
])
def test_invalid_input_is_rejected_with_422(client, override):
    r = client.post("/predict", json=dict(LEGIT, **override))
    assert r.status_code == 422, override


@pytest.mark.parametrize("missing", ["amount", "hourOfDay", "txnCount10m", "newDevice", "countryMismatch"])
def test_missing_required_fields_are_rejected(client, missing):
    body = {k: v for k, v in LEGIT.items() if k != missing}
    assert client.post("/predict", json=body).status_code == 422


def test_non_json_body_is_rejected(client):
    assert client.post("/predict", content="not json", headers={"Content-Type": "application/json"}).status_code == 422


def test_model_info_exposes_version_and_metrics(client):
    info = client.get("/model/info").json()
    assert info["modelVersion"] == "v-test"
    assert "rocAuc" in info["metrics"]
    assert info["labels"] == {"positive": "FRAUD", "negative": "LEGITIMATE"}


def test_api_key_protects_predict_and_model_info_but_not_health(trained):
    with TestClient(create_app(model_dir=trained["dir"], api_key="a-long-test-secret")) as secured:
        assert secured.get("/health").status_code == 200
        assert secured.post("/predict", json=LEGIT).status_code == 401
        assert secured.post("/predict", json=LEGIT, headers={"X-API-Key": "wrong"}).status_code == 401
        assert secured.get("/model/info").status_code == 401
        ok = secured.post("/predict", json=LEGIT, headers={"X-API-Key": "a-long-test-secret"})
        assert ok.status_code == 200


def test_service_starts_without_a_model_and_reports_it(tmp_path):
    with TestClient(create_app(model_dir=tmp_path / "empty", api_key="")) as degraded:
        health = degraded.get("/health")
        assert health.status_code == 503
        assert health.json() == {"status": "DEGRADED", "modelLoaded": False, "modelVersion": None}
        assert degraded.post("/predict", json=LEGIT).status_code == 503
        assert degraded.get("/model/info").status_code == 503
