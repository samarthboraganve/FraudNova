"""Runtime settings from environment variables (and the repo-root .env shared with the Java services)."""
import os
from pathlib import Path

from dotenv import load_dotenv

ROOT = Path(__file__).resolve().parents[1]          # the ml-service folder
load_dotenv(ROOT.parent / ".env")                   # real environment variables always win over .env


def model_dir() -> Path:
    return Path(os.getenv("MODEL_DIR", str(ROOT / "models")))


def api_key():
    """Optional shared secret. When ML_API_KEY is set, /predict and /model/info require header X-API-Key."""
    value = os.getenv("ML_API_KEY", "").strip()
    return value or None


def assistant_settings():
    """AI assistant settings. Defaults are privacy-safe: local template provider, no external calls."""
    from app.assistant import AssistantSettings
    import secrets
    return AssistantSettings(
        provider=os.getenv("ASSISTANT_PROVIDER", "template"),
        api_key=os.getenv("ANTHROPIC_API_KEY", ""),
        model=os.getenv("ASSISTANT_MODEL", "claude-haiku-5-5"),
        allow_external=os.getenv("ASSISTANT_ALLOW_EXTERNAL", "false").strip().lower() == "true",
        timeout_seconds=float(os.getenv("ASSISTANT_TIMEOUT_SECONDS", "15")),
        salt=os.getenv("ASSISTANT_PSEUDONYM_SALT") or secrets.token_hex(16),
    )
