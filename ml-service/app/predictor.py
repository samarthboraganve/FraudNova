"""Loads the trained pipeline once and turns feature dictionaries into fraud probabilities."""
import json
import logging
from pathlib import Path

import joblib
import pandas as pd
import sklearn

from app.explain import ExplanationNotSupported, ShapExplainer
from app.feature_engineering import RAW_COLUMNS

log = logging.getLogger("fraudnova.ml")


class ModelNotAvailableError(RuntimeError):
    pass


class Predictor:
    def __init__(self, pipeline, metadata: dict):
        self.pipeline = pipeline
        self.metadata = metadata
        self.threshold = float(metadata["threshold"])
        self.version = str(metadata["modelVersion"])
        try:
            self.explainer = ShapExplainer(pipeline, metadata)
        except ExplanationNotSupported as exc:
            log.warning("Explanations are disabled: %s", exc)
            self.explainer = None

    @classmethod
    def load(cls, model_dir) -> "Predictor":
        """
        SECURITY NOTE: joblib files are pickles; loading one runs code. Only ever load model files you trained
        yourself or received from a trusted source, never from user input.
        """
        model_dir = Path(model_dir)
        model_path, meta_path = model_dir / "model.joblib", model_dir / "metadata.json"
        if not model_path.exists() or not meta_path.exists():
            raise ModelNotAvailableError(f"model.joblib / metadata.json not found in {model_dir}")
        metadata = json.loads(meta_path.read_text())
        trained_with = metadata.get("libraries", {}).get("scikit-learn")
        if trained_with and trained_with != sklearn.__version__:
            log.warning("Model was trained with scikit-learn %s but %s is installed. Loading may fail or behave "
                        "differently; retrain with: python -m training.train", trained_with, sklearn.__version__)
        pipeline = joblib.load(model_path)
        log.info("Loaded model %s (%s), threshold %.3f", metadata["modelVersion"], metadata.get("algorithm"), float(metadata["threshold"]))
        return cls(pipeline, metadata)

    def explain(self, features: dict) -> dict:
        if self.explainer is None:
            raise ExplanationNotSupported("explanations are not available for this model")
        return self.explainer.explain(features)

    def predict(self, features: dict):
        """features use the camelCase contract names. Returns (probability, label)."""
        frame = pd.DataFrame([features], columns=RAW_COLUMNS)
        probability = float(self.pipeline.predict_proba(frame)[0, 1])
        probability = min(1.0, max(0.0, probability))
        label = self.metadata["labels"]["positive"] if probability >= self.threshold else self.metadata["labels"]["negative"]
        return probability, label
