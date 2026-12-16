import pytest
from fastapi.testclient import TestClient

from app.main import create_app
from training.train import train


@pytest.fixture(scope="session")
def trained(tmp_path_factory):
    """Trains a small but real model once per test session (about 10 seconds) into a temporary folder."""
    out = tmp_path_factory.mktemp("model")
    data = tmp_path_factory.mktemp("data") / "transactions.csv"
    metadata = train(data_path=data, output_dir=out, version="v-test", seed=7, accounts=500, days=60,
                     regenerate=True, verbose=False)
    return {"dir": out, "meta": metadata}


@pytest.fixture(scope="session")
def client(trained):
    with TestClient(create_app(model_dir=trained["dir"], api_key="")) as c:
        yield c


FRAUD = {"amount": 90000.0, "amountToAvgRatio": 12.4, "hourOfDay": 3, "dayOfWeek": 5, "txnCount10m": 6,
         "txnCount1h": 7, "txnCount24h": 9, "failedAttempts1h": 3, "newDevice": True, "countryMismatch": True,
         "merchantCategory": "ELECTRONICS"}
LEGIT = {"amount": 800.0, "amountToAvgRatio": 0.9, "hourOfDay": 14, "dayOfWeek": 3, "txnCount10m": 1,
         "txnCount1h": 1, "txnCount24h": 2, "failedAttempts1h": 0, "newDevice": False, "countryMismatch": False,
         "merchantCategory": "GROCERY"}
