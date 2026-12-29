"""Entraîne l'Isolation Forest et écrit model.pkl + model_meta.json (=> ligne ModelVersion).

Nettoyage appliqué : suppression des valeurs nulles / négatives et des exécutions FAILED
(déjà gérées par les règles). Pas de normalisation (inutile pour Isolation Forest).
"""
import argparse
import json
import sys
from datetime import datetime, timezone
from pathlib import Path

import joblib
import pandas as pd
from sklearn.ensemble import IsolationForest

sys.path.append(str(Path(__file__).resolve().parent.parent))
from app import config  # noqa: E402
from app.model import FEATURES  # noqa: E402


def clean(df: pd.DataFrame) -> pd.DataFrame:
    if "executionStatus" in df.columns:
        df = df[df["executionStatus"] != "FAILED"]
    df = df[FEATURES].dropna()
    return df[(df >= 0).all(axis=1)]


def main():
    p = argparse.ArgumentParser()
    p.add_argument("--data", default=str(config.DATASET_PATH))
    p.add_argument("--contamination", type=float, default=0.05)
    p.add_argument("--trees", type=int, default=100)
    p.add_argument("--source", default="synthetic", help="synthetic | real_m3")
    a = p.parse_args()

    df = clean(pd.read_csv(a.data))
    if len(df) < 100:
        sys.exit(f"Trop peu de lignes après nettoyage ({len(df)}). Minimum conseillé : 300.")

    model = IsolationForest(n_estimators=a.trees, contamination=a.contamination,
                            random_state=42).fit(df[FEATURES])

    config.MODEL_PATH.parent.mkdir(parents=True, exist_ok=True)
    joblib.dump(model, config.MODEL_PATH)

    meta = {
        "name": f"iforest-{datetime.now(timezone.utc):%Y%m%d-%H%M%S}",
        "algorithm": "IsolationForest",
        "contamination": a.contamination,
        "thresholdScore": round(float(-model.offset_), 4),
        "features": FEATURES,
        "trainingRows": int(len(df)),
        "dataSource": a.source,
        "active": True,
        "trainedAt": datetime.now(timezone.utc).isoformat(),
    }
    config.META_PATH.write_text(json.dumps(meta, indent=2), encoding="utf-8")
    print("Modèle entraîné :", json.dumps(meta, indent=2))


if __name__ == "__main__":
    main()
