"""
Request/response models. JSON uses camelCase (the contract with the Java service); Python code uses snake_case.
Pydantic validates every request BEFORE it reaches the model: wrong types, out-of-range values and
inconsistent counts are rejected with HTTP 422 and a message naming the field.
"""
from typing import Any, Literal, Optional

from pydantic import BaseModel, ConfigDict, Field, StrictBool, model_validator


def to_camel(name: str) -> str:
    """snake_case -> camelCase, capitalising only the letter after an underscore.
    (pydantic's built-in to_camel would turn txn_count10m into txnCount10M, which breaks the contract.)"""
    head, *tail = name.split("_")
    return head + "".join(word[:1].upper() + word[1:] for word in tail)


class CamelModel(BaseModel):
    # protected_namespaces=() because fields such as "model_version" would otherwise trigger a warning
    model_config = ConfigDict(alias_generator=to_camel, populate_by_name=True, protected_namespaces=())


class PredictRequest(CamelModel):
    amount: float = Field(ge=0, le=1e12, allow_inf_nan=False)
    amount_to_avg_ratio: float = Field(ge=0, le=1e9, allow_inf_nan=False)
    hour_of_day: int = Field(ge=0, le=23)
    day_of_week: int = Field(ge=1, le=7, description="ISO day: 1 = Monday ... 7 = Sunday")
    txn_count10m: int = Field(ge=1, le=100000, description="transactions in the last 10 minutes, including this one")
    txn_count1h: int = Field(ge=1, le=100000)
    txn_count24h: int = Field(ge=1, le=100000)
    failed_attempts1h: int = Field(ge=0, le=100000)
    new_device: StrictBool
    country_mismatch: StrictBool
    merchant_category: Optional[str] = Field(default=None, max_length=40)

    @model_validator(mode="after")
    def counts_must_be_consistent(self):
        # the windows are nested (10 min within 1 h within 24 h), so these always hold for data from the Java service
        if not (self.txn_count10m <= self.txn_count1h <= self.txn_count24h):
            raise ValueError("txnCount10m <= txnCount1h <= txnCount24h must hold")
        if self.failed_attempts1h > self.txn_count1h:
            raise ValueError("failedAttempts1h cannot exceed txnCount1h")
        return self


class PredictResponse(CamelModel):
    fraud_probability: float = Field(ge=0, le=1)
    prediction_label: Literal["FRAUD", "LEGITIMATE"]
    model_version: str


class HealthResponse(CamelModel):
    status: Literal["UP", "DEGRADED"]
    model_loaded: bool
    model_version: Optional[str] = None


class Factor(CamelModel):
    feature: str
    value: Any = None
    contribution: float
    direction: Literal["increases", "decreases"]
    impact_percent: float


class ExplainResponse(CamelModel):
    base_value: float
    base_probability: float
    log_odds: float
    probability: float
    unit: str
    model_version: str
    factors: list[Factor]


ModelInfo = dict[str, Any]
