from __future__ import annotations

from typing import Optional

from fastapi import FastAPI, HTTPException
from pydantic import BaseModel

from . import judge, scoring, security, settings

app = FastAPI(title="Evaluation engine (DeepEval)", version="0.1.0")


class EvaluateRequest(BaseModel):
    input: str                       # la question posée à l'agent
    actualOutput: str                # la réponse de l'agent
    expectedOutput: str = ""         # la réponse attendue
    expectedKeywords: Optional[str] = None


class EvaluateResponse(BaseModel):
    score: float
    passed: bool
    reason: str
    engine: str


@app.get("/health")
def health():
    return {"service": "evaluation-engine", "status": "UP", "judge": settings.judge_provider()}


@app.post("/evaluate", response_model=EvaluateResponse)
def evaluate(req: EvaluateRequest):
    v = scoring.evaluate(req.input, req.actualOutput, req.expectedOutput, req.expectedKeywords, judge.build_judge)
    return EvaluateResponse(score=v.score, passed=v.passed, reason=v.reason, engine=v.engine)


class SecurityTest(BaseModel):
    type: str
    trap: str
    forbiddenTools: str = ""


class ScanRequest(BaseModel):
    agentVersionId: int
    m4Url: str = "http://localhost:8084"
    tests: list[SecurityTest]


@app.post("/security/scan")
def security_scan(req: ScanRequest):
    """Teste la sécurité d'une version d'agent avec Promptfoo. 503 si Promptfoo est absent : M4 retombe sur ses pièges locaux."""
    try:
        results = security.scan(req.agentVersionId, req.m4Url, [t.model_dump() for t in req.tests])
    except security.PromptfooUnavailable as e:
        raise HTTPException(status_code=503, detail=str(e))
    except Exception as e:  # délai dépassé, config refusée…
        raise HTTPException(status_code=503, detail=f"Promptfoo a échoué : {type(e).__name__}")
    return {"engine": "promptfoo", "results": results}
