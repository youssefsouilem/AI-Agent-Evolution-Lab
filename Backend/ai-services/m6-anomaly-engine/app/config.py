"""Seuils des règles déterministes (modifiables via variables d'environnement)."""
import os
from pathlib import Path

BASE_DIR = Path(__file__).resolve().parent.parent
MODEL_PATH = Path(os.getenv("M6_MODEL_PATH", BASE_DIR / "models" / "model.pkl"))
META_PATH = Path(os.getenv("M6_META_PATH", BASE_DIR / "models" / "model_meta.json"))
DATASET_PATH = Path(os.getenv("M6_DATASET_PATH", BASE_DIR / "data" / "normal_executions.csv"))

# Seuils des règles (source = RULE)
DEFAULT_MAX_ATTEMPTS = int(os.getenv("M6_MAX_ATTEMPTS", 3))
DEFAULT_TIMEOUT_MS = int(os.getenv("M6_TIMEOUT_MS", 10000))
MAX_TOKENS_THRESHOLD = int(os.getenv("M6_MAX_TOKENS", 4000))
