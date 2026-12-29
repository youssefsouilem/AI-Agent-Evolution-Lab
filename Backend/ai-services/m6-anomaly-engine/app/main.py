"""M6 — moteur de scoring (FastAPI). Spring Boot garde la logique métier (BD, alertes, RabbitMQ)."""
from contextlib import asynccontextmanager

from fastapi import FastAPI, HTTPException

from .model import model_service
from .rules import evaluate_rules
from .schemas import (
    AnomalyReason, DetectionSource, DetectRequest, DetectResponse,
    ScoreRequest, ScoreResponse, Severity,
)


@asynccontextmanager
async def lifespan(_: FastAPI):
    if not model_service.load():
        print("[M6] Modèle absent : mode règles seules (RULE).")
    yield


app = FastAPI(title="M6 Anomaly Engine", version="1.0.0", lifespan=lifespan)


@app.get("/health")
def health():
    return {"status": "UP", "modelLoaded": model_service.loaded}


@app.get("/model/info")
def model_info():
    if not model_service.loaded:
        raise HTTPException(status_code=404, detail="Aucun modèle actif")
    return model_service.meta


@app.post("/model/reload")
def reload_model():
    if not model_service.load():
        raise HTTPException(status_code=404, detail="Aucun modèle trouvé")
    return {"reloaded": True, "model": model_service.meta.get("name")}


@app.post("/score", response_model=ScoreResponse)
def score(req: ScoreRequest):
    """Appelé par Spring Boot : renvoie uniquement le score Isolation Forest."""
    result = model_service.score(req.durationMs, req.tokensUsed, req.retryCount)
    if result is None:
        raise HTTPException(status_code=503, detail="Modèle indisponible (utiliser les règles seules)")
    return result


@app.post("/detect", response_model=DetectResponse)
def detect(req: DetectRequest):
    """Pipeline complet : règles d'abord, puis Isolation Forest."""
    # 1. Règles déterministes
    rule = evaluate_rules(req.status, req.durationMs, req.tokensUsed,
                          req.retryCount, req.maxAttempts, req.timeoutMs)
    if rule and rule[0] == Severity.CRITICAL:
        sev, reason, blocking = rule
        return DetectResponse(executionId=req.executionId, anomalyDetected=True,
                              severity=sev, reason=reason, blocking=blocking,
                              source=DetectionSource.RULE)

    # 2. Isolation Forest (jamais bloquant)
    ml = model_service.score(req.durationMs, req.tokensUsed, req.retryCount)
    if rule:  # règle MINOR (latence / tokens)
        sev, reason, blocking = rule
        return DetectResponse(executionId=req.executionId, anomalyDetected=True,
                              severity=sev, reason=reason, blocking=blocking,
                              source=DetectionSource.RULE,
                              anomalyScore=ml["anomalyScore"] if ml else None)
    if ml and ml["outlier"]:
        return DetectResponse(executionId=req.executionId, anomalyDetected=True,
                              severity=Severity.MINOR, reason=AnomalyReason.STATISTICAL_OUTLIER,
                              blocking=False, source=DetectionSource.ISOLATION_FOREST,
                              anomalyScore=ml["anomalyScore"])

    # 3. Normal
    return DetectResponse(executionId=req.executionId, anomalyDetected=False,
                          severity=Severity.NONE, reason=AnomalyReason.NONE, blocking=False,
                          anomalyScore=ml["anomalyScore"] if ml else None)
