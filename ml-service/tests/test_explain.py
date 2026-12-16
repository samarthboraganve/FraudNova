import math

import joblib
import pandas as pd
import pytest
from fastapi.testclient import TestClient
from sklearn.linear_model import LogisticRegression

from app.explain import ExplanationNotSupported, ShapExplainer
from app.feature_engineering import RAW_COLUMNS
from app.main import create_app
from tests.conftest import FRAUD, LEGIT
from training.generate_dataset import generate_transactions
from training.preprocess import clean
from training.train import build_pipeline


def sigmoid(x):
    return 1 / (1 + math.exp(-x))


@pytest.fixture(scope="module")
def explainer(trained):
    pipeline = joblib.load(trained["dir"] / "model.joblib")
    return ShapExplainer(pipeline, trained["meta"]), pipeline


def test_contributions_add_up_to_the_models_own_prediction(explainer):
    shap_explainer, pipeline = explainer
    for features in (FRAUD, LEGIT, dict(LEGIT, amount=6000.0, amountToAvgRatio=6.0, newDevice=True)):
        result = shap_explainer.explain(features)
        model_p = pipeline.predict_proba(pd.DataFrame([features], columns=RAW_COLUMNS))[0, 1]
        assert result["probability"] == pytest.approx(model_p, abs=2e-3)
        assert result["baseValue"] + sum(f["contribution"] for f in result["factors"]) == pytest.approx(result["logOdds"], abs=2e-3)


def test_every_raw_feature_is_explained_and_sorted_by_impact(explainer):
    result = explainer[0].explain(FRAUD)
    assert [f["feature"] for f in result["factors"]] and {f["feature"] for f in result["factors"]} == set(RAW_COLUMNS)
    impacts = [abs(f["contribution"]) for f in result["factors"]]
    assert impacts == sorted(impacts, reverse=True)
    assert sum(f["impactPercent"] for f in result["factors"]) == pytest.approx(100, abs=1.0)
    assert result["unit"] == "log-odds"


def test_fraud_case_is_pushed_up_and_legitimate_case_is_pushed_down(explainer):
    fraud = explainer[0].explain(FRAUD)
    legit = explainer[0].explain(LEGIT)
    assert fraud["logOdds"] > fraud["baseValue"]
    assert legit["logOdds"] < legit["baseValue"]
    assert any(f["direction"] == "increases" for f in fraud["factors"][:3])
    assert fraud["factors"][0]["direction"] == "increases"


def test_factor_values_echo_the_input_and_missing_category_is_unknown(explainer):
    result = explainer[0].explain(dict(FRAUD, merchantCategory=None))
    by_feature = {f["feature"]: f for f in result["factors"]}
    assert by_feature["txnCount1h"]["value"] == 7
    assert by_feature["merchantCategory"]["value"] == "UNKNOWN"


def test_linear_models_are_explained_exactly_too(tmp_path):
    df, _ = clean(generate_transactions(n_accounts=250, days=45, seed=21))
    pipeline = build_pipeline(LogisticRegression(max_iter=2000)).fit(df[RAW_COLUMNS], df["isFraud"])
    means = pipeline[:-1].transform(df[RAW_COLUMNS]).mean(axis=0)
    meta = {"explainer": {"means": [float(m) for m in means]}}
    result = ShapExplainer(pipeline, meta).explain(FRAUD)
    model_p = pipeline.predict_proba(pd.DataFrame([FRAUD], columns=RAW_COLUMNS))[0, 1]
    assert result["probability"] == pytest.approx(model_p, abs=2e-3)


def test_linear_model_without_saved_means_is_reported_as_unsupported():
    df, _ = clean(generate_transactions(n_accounts=120, days=30, seed=22))
    pipeline = build_pipeline(LogisticRegression(max_iter=500)).fit(df[RAW_COLUMNS], df["isFraud"])
    with pytest.raises(ExplanationNotSupported):
        ShapExplainer(pipeline, {})


def test_explain_endpoint_returns_the_contract_shape(client):
    r = client.post("/explain", json=FRAUD)
    assert r.status_code == 200, r.text
    body = r.json()
    assert set(body) == {"baseValue", "baseProbability", "logOdds", "probability", "unit", "modelVersion", "factors"}
    assert body["modelVersion"] == "v-test"
    assert set(body["factors"][0]) == {"feature", "value", "contribution", "direction", "impactPercent"}
    assert body["probability"] == pytest.approx(client.post("/predict", json=FRAUD).json()["fraudProbability"], abs=2e-3)


def test_explain_endpoint_validates_input_like_predict(client):
    assert client.post("/explain", json=dict(FRAUD, hourOfDay=30)).status_code == 422


def test_explain_requires_the_api_key_when_one_is_configured(trained):
    with TestClient(create_app(model_dir=trained["dir"], api_key="another-long-secret")) as secured:
        assert secured.post("/explain", json=FRAUD).status_code == 401
        assert secured.post("/explain", json=FRAUD, headers={"X-API-Key": "another-long-secret"}).status_code == 200


def test_explain_is_501_when_the_model_cannot_be_explained(trained):
    with TestClient(create_app(model_dir=trained["dir"], api_key="")) as c:
        c.app.state.predictor.explainer = None
        assert c.post("/explain", json=FRAUD).status_code == 501
