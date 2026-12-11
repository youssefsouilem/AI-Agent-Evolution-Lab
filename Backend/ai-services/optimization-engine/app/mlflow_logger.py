"""Envoi (facultatif) des essais vers MLflow. Ne bloque JAMAIS l'optimisation : toute erreur est ignorée."""
from __future__ import annotations

import logging
import os
import threading

log = logging.getLogger("engine.mlflow")
URI = os.getenv("MLFLOW_TRACKING_URI", "")


def enabled() -> bool:
    return bool(URI)


def log_trial(study_id: int, trial_number: int, payload: dict) -> None:
    """payload = {params:{}, metrics:{}, tags:{}}. Exécuté dans un thread pour ne jamais retarder la recherche."""
    if not enabled():
        return

    def run() -> None:
        try:
            import mlflow  # import tardif : le paquet est facultatif
            mlflow.set_tracking_uri(URI)
            mlflow.set_experiment(f"m5-study-{study_id}")
            with mlflow.start_run(run_name=f"trial-{trial_number}"):
                mlflow.log_params({k: str(v) for k, v in payload.get("params", {}).items()})
                mlflow.log_metrics({k: float(v) for k, v in payload.get("metrics", {}).items() if v is not None})
                mlflow.set_tags({k: str(v) for k, v in payload.get("tags", {}).items()})
        except Exception as exc:
            log.warning("MLflow indisponible, essai non enregistré : %s", exc)

    threading.Thread(target=run, daemon=True).start()
