"""Cross-language contract checks: the Java records (fraud-service) and this service must agree on field names."""
import re
from pathlib import Path

import pytest

from app.feature_engineering import RAW_COLUMNS
from app.schemas import PredictRequest, PredictResponse

JAVA_ML = Path(__file__).resolve().parents[2] / "services" / "fraud-service" / "src" / "main" / "java" / "com" / "fraudnova" / "fraud" / "ml"
needs_java = pytest.mark.skipif(not JAVA_ML.exists(), reason="Java sources not next to ml-service")


def record_components(java_file: str):
    source = (JAVA_ML / java_file).read_text()
    body = re.search(r"public record \w+\((.*?)\)\s*\{", source, re.S).group(1)
    return [part.strip().split()[-1] for part in body.split(",") if part.strip()]


@needs_java
def test_java_request_record_matches_the_model_input_columns():
    assert set(record_components("MlFeatures.java")) == set(RAW_COLUMNS)


@needs_java
def test_java_request_record_matches_the_api_schema_aliases():
    assert set(record_components("MlFeatures.java")) == {f.alias for f in PredictRequest.model_fields.values()}


@needs_java
def test_java_response_record_matches_the_api_response():
    assert set(record_components("MlPrediction.java")) == {f.alias for f in PredictResponse.model_fields.values()}
