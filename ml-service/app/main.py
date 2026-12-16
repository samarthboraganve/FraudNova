"""
FraudNova ML service.   Run:  uvicorn app.main:app --port 8000

  POST /predict     fraud probability for one transaction's features      (used by the Java fraud-service)
  GET  /health      liveness + whether a model is loaded (503 when not)
  GET  /model/info  version, algorithm, evaluation metrics, training data summary

The service never sees names, card data or account ids: only the 11 numeric/boolean features of the contract.
If it is down or slow, the Java fraud-service falls back to rule-based scoring, so it is an optional signal.
"""
import logging
import secrets
from contextlib import asynccontextmanager
from pathlib import Path
from typing import Optional

from fastapi import Depends, FastAPI, Header, HTTPException
from fastapi.responses import JSONResponse

from app import config
from app.assistant import AssistantRequest, AssistantResponse, AssistantService
from app.explain import ExplanationNotSupported
from app.predictor import Predictor
from app.schemas import ExplainResponse, HealthResponse, ModelInfo, PredictRequest, PredictResponse

logging.basicConfig(level=logging.INFO, format="%(asctime)s %(levelname)s %(name)s: %(message)s")
log = logging.getLogger("fraudnova.ml")


def create_app(model_dir: Optional[Path] = None, api_key: Optional[str] = None,
               assistant: Optional[AssistantService] = None) -> FastAPI:
    resolved_dir = Path(model_dir) if model_dir else config.model_dir()
    assistant_service = assistant or AssistantService(config.assistant_settings())
    resolved_key = (api_key if api_key is not None else config.api_key()) or None   # empty string means "no key"

    @asynccontextmanager
    async def lifespan(app: FastAPI):
        try:
            app.state.predictor = Predictor.load(resolved_dir)
        except Exception as exc:    # the service still starts so /health can report the problem
            log.error("Model could not be loaded from %s: %s. Train one with: python -m training.train", resolved_dir, exc)
            app.state.predictor = None
        if resolved_key is None:
            log.warning("ML_API_KEY is not set: the API is open. Fine for local development, set it elsewhere.")
        yield

    app = FastAPI(title="FraudNova ML Service", version="1.0.0", lifespan=lifespan)

    def require_api_key(x_api_key: Optional[str] = Header(default=None)):
        if resolved_key is None:
            return
        if x_api_key is None or not secrets.compare_digest(x_api_key.encode(), resolved_key.encode()):
            raise HTTPException(status_code=401, detail="Invalid or missing API key")

    def predictor_or_503() -> Predictor:
        predictor = app.state.predictor
        if predictor is None:
            raise HTTPException(status_code=503, detail="Model not loaded")
        return predictor

    @app.get("/health", response_model=HealthResponse)
    def health():
        predictor = app.state.predictor
        body = HealthResponse(status="UP" if predictor else "DEGRADED", model_loaded=predictor is not None,
                              model_version=predictor.version if predictor else None)
        return JSONResponse(status_code=200 if predictor else 503, content=body.model_dump(by_alias=True))

    @app.post("/predict", response_model=PredictResponse, dependencies=[Depends(require_api_key)])
    def predict(request: PredictRequest):
        predictor = predictor_or_503()
        probability, label = predictor.predict(request.model_dump(by_alias=True))
        return PredictResponse(fraud_probability=round(probability, 6), prediction_label=label,
                               model_version=predictor.version)

    @app.post("/explain", response_model=ExplainResponse, dependencies=[Depends(require_api_key)])
    def explain(request: PredictRequest):
        """SHAP: per-feature contribution (log-odds) to this transaction's fraud probability."""
        predictor = predictor_or_503()
        try:
            result = predictor.explain(request.model_dump(by_alias=True))
        except ExplanationNotSupported as exc:
            raise HTTPException(status_code=501, detail=str(exc))
        return ExplainResponse(model_version=predictor.version, **result)

    @app.post("/assistant/explain-case", response_model=AssistantResponse, dependencies=[Depends(require_api_key)])
    def assistant_explain_case(request: AssistantRequest):
        """Advisory narrative for an analyst. Redacts everything before any external model sees it."""
        explanation = None
        predictor = app.state.predictor
        if predictor is not None and predictor.explainer is not None:
            explanation = predictor.explain(request.features.model_dump(by_alias=True))
        return assistant_service.explain_case(request, explanation)

    @app.get("/model/info", response_model=ModelInfo, dependencies=[Depends(require_api_key)])
    def model_info():
        return predictor_or_503().metadata

    return app


app = create_app()
