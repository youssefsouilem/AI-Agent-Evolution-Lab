from __future__ import annotations

from typing import Optional

from fastapi import FastAPI, HTTPException
from pydantic import BaseModel

from . import judge, scoring, settings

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
