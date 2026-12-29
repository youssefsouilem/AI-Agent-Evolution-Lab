"""Chargement et scoring du modèle Isolation Forest."""
import json
import threading
from typing import Optional

import joblib
import pandas as pd

from . import config

FEATURES = ["durationMs", "tokensUsed", "retryCount"]


class ModelService:
    def __init__(self) -> None:
        self._model = None
        self._meta: dict = {}
        self._lock = threading.Lock()

    @property
    def loaded(self) -> bool:
        return self._model is not None

    @property
    def meta(self) -> dict:
        return self._meta

    def load(self) -> bool:
        """Charge le modèle actif. Retourne False s'il est absent (=> règles seules)."""
        if not config.MODEL_PATH.exists():
            return False
        with self._lock:
            self._model = joblib.load(config.MODEL_PATH)
            if config.META_PATH.exists():
                self._meta = json.loads(config.META_PATH.read_text(encoding="utf-8"))
        return True

    def score(self, duration_ms: int, tokens_used: int, retry_count: int) -> Optional[dict]:
        if not self.loaded:
            return None
        x = pd.DataFrame([[duration_ms, tokens_used, retry_count]], columns=FEATURES)
        # score_samples : proche de 0 = normal, proche de -1 = anormal
        anomaly_score = float(-self._model.score_samples(x)[0])
        threshold = float(-self._model.offset_)
        return {
            "anomalyScore": round(anomaly_score, 4),
            "thresholdScore": round(threshold, 4),
            "outlier": anomaly_score > threshold,
            "modelVersion": self._meta.get("name", "unknown"),
        }


model_service = ModelService()
