"""Moteur Optuna de M5 (mode ask/tell). Spring Boot garde la logique métier, ce service ne fait que la recherche."""
from __future__ import annotations

import logging
import os
from threading import Lock
from typing import Any, Literal, Optional

import optuna
from fastapi import Depends, FastAPI, Header, HTTPException
from optuna.distributions import CategoricalDistribution, FloatDistribution, IntDistribution
from optuna.trial import TrialState
from pydantic import BaseModel, Field

from . import convergence, mlflow_logger

logging.basicConfig(level=logging.INFO)
optuna.logging.set_verbosity(optuna.logging.WARNING)

STORAGE = os.getenv("OPTUNA_STORAGE", "sqlite:///optuna.db")  # en production : postgresql+psycopg2://...
ENGINE_KEY = os.getenv("ENGINE_KEY", "")  # secret partagé avec M5 (facultatif en local)

app = FastAPI(title="M5 optimization-engine", version="1.0.0")

# Une seule écriture à la fois dans la base d'Optuna. Sans ce verrou, une étude supprimée pendant sa création laisse
# un essai orphelin, et l'étude suivante le reprend à la place de ses réglages de départ (SQLite réutilise les numéros).
LOCK = Lock()


def guard(x_engine_key: str = Header(default="")) -> None:
    if ENGINE_KEY and x_engine_key != ENGINE_KEY:
        raise HTTPException(401, "Clé du moteur invalide")


def name_of(study_id: int) -> str:
    return f"m5-study-{study_id}"


def load(study_id: int) -> optuna.Study:
    try:
        return optuna.load_study(study_name=name_of(study_id), storage=STORAGE)
    except KeyError:
        raise HTTPException(404, "Étude Optuna inconnue")


def distributions(space: dict[str, dict]) -> dict[str, Any]:
    out: dict[str, Any] = {}
    for key, sp in space.items():
        kind = sp["type"]
        if kind == "categorical":
            out[key] = CategoricalDistribution(list(sp["choices"]))
        elif kind == "int":
            out[key] = IntDistribution(int(sp["low"]), int(sp["high"]))
        elif kind == "float":
            out[key] = FloatDistribution(float(sp["low"]), float(sp["high"]))
        else:
            raise HTTPException(400, f"Type de réglage inconnu : {kind}")
    return out


def make_sampler(name: str, seed: Optional[int]) -> optuna.samplers.BaseSampler:
    if name == "RANDOM":
        return optuna.samplers.RandomSampler(seed=seed)
    return optuna.samplers.TPESampler(seed=seed, n_startup_trials=8)


class CreateStudy(BaseModel):
    studyId: int
    sampler: Literal["TPE", "RANDOM"] = "TPE"
    seed: Optional[int] = None
    searchSpace: dict[str, dict]
    baselineParams: dict[str, Any]  # configuration actuelle de l'agent = essai n°0


class AskBody(BaseModel):
    searchSpace: dict[str, dict]


class TellBody(BaseModel):
    trialNumber: int
    value: float
    state: Literal["COMPLETE", "FAIL"] = "COMPLETE"
    log: Optional[dict] = None  # {params, metrics, tags} pour MLflow


@app.get("/health")
def health() -> dict:
    return {"status": "UP", "optuna": optuna.__version__, "mlflow": mlflow_logger.enabled()}


@app.post("/studies", dependencies=[Depends(guard)], status_code=201)
def create_study(body: CreateStudy) -> dict:
    """Crée l'étude (ou la reprend si elle existe déjà). L'essai de départ est injecté une seule fois."""
    with LOCK:
        study = optuna.create_study(
            study_name=name_of(body.studyId), storage=STORAGE, direction="maximize",
            sampler=make_sampler(body.sampler, body.seed), load_if_exists=True,
        )
        resumed = len(study.trials) > 0
        interrupted = 0
        for t in study.get_trials(deepcopy=False):  # reprise : les essais restés "en cours" sont abandonnés
            if t.state == TrialState.RUNNING:
                study.tell(t.number, state=TrialState.FAIL)
                interrupted += 1
        if not resumed:
            # Gardés dans l'étude : "ask" en a besoin à chaque essai
            study.set_user_attr("sampler", body.sampler)
            study.set_user_attr("seed", body.seed)
            keys = body.searchSpace.keys()
            study.enqueue_trial({k: v for k, v in body.baselineParams.items() if k in keys})
        return {"studyId": body.studyId, "resumed": resumed, "interrupted": interrupted, "trials": len(study.trials)}


@app.post("/studies/{study_id}/ask", dependencies=[Depends(guard)])
def ask(study_id: int, body: AskBody) -> dict:
    with LOCK:
        study = load(study_id)
        # Méthode et graine choisies par l'utilisateur. On ajoute le numéro de l'essai, sinon chaque essai aurait le même tirage.
        seed = study.user_attrs.get("seed")
        study.sampler = make_sampler(study.user_attrs.get("sampler", "TPE"), None if seed is None else seed + len(study.trials))
        trial = study.ask(fixed_distributions=distributions(body.searchSpace))
        return {"trialNumber": trial.number, "params": trial.params}


@app.post("/studies/{study_id}/tell", dependencies=[Depends(guard)])
def tell(study_id: int, body: TellBody) -> dict:
    with LOCK:
        study = load(study_id)
        if body.state == "FAIL":
            study.tell(body.trialNumber, state=TrialState.FAIL)
        else:
            study.tell(body.trialNumber, body.value)
    if body.log:
        mlflow_logger.log_trial(study_id, body.trialNumber, body.log)
    return {"trialNumber": body.trialNumber, "state": body.state}


@app.get("/studies/{study_id}/convergence", dependencies=[Depends(guard)])
def get_convergence(study_id: int, noise: float = 2.0, minTrials: int = 10, nParams: int = 4) -> dict:
    return convergence.evaluate(load(study_id), noise=noise, n_params=nParams, min_trials=minTrials)


@app.get("/studies/{study_id}/importance", dependencies=[Depends(guard)])
def importance(study_id: int) -> list[dict]:
    study = load(study_id)
    done = [t for t in study.get_trials(deepcopy=False) if t.state == TrialState.COMPLETE]
    if len(done) < 10:
        raise HTTPException(409, "Pas assez d'essais terminés (10 minimum)")
    try:
        imp = optuna.importance.get_param_importances(study)
    except Exception as exc:
        raise HTTPException(409, f"Importance non calculable : {exc}")
    return [{"param": k, "importance": round(v, 4)} for k, v in sorted(imp.items(), key=lambda kv: -kv[1])]


@app.delete("/studies/{study_id}", dependencies=[Depends(guard)], status_code=204)
def delete_study(study_id: int) -> None:
    with LOCK:
        try:
            optuna.delete_study(study_name=name_of(study_id), storage=STORAGE)
        except KeyError:
            pass
