"""Arrêt anticipé automatique : marge d'amélioration restante comparée au bruit de mesure.

Méthode 1 (précise)  : borne de regret d'Optuna (RegretBoundEvaluator). Demande torch + scipy.
Méthode 2 (secours)  : stagnation. La marge = progrès du meilleur score sur les `max(8, 2 x nbRéglages)`
                       derniers essais. Utilisée si la méthode 1 n'est pas disponible ou échoue.
"""
from __future__ import annotations

import logging
import math
from typing import Optional

import optuna
from optuna.trial import TrialState

log = logging.getLogger("engine.convergence")


def _scores(study: optuna.Study) -> list[float]:
    done = [t for t in study.get_trials(deepcopy=False) if t.state == TrialState.COMPLETE and t.value is not None]
    return [t.value for t in sorted(done, key=lambda t: t.number)]


def _regret_bound(study: optuna.Study, noise: float) -> Optional[float]:
    try:  # pragma: no cover - dépend de torch/scipy
        from optuna.terminator import RegretBoundEvaluator, StaticErrorEvaluator
        trials = [t for t in study.get_trials(deepcopy=False) if t.state == TrialState.COMPLETE]
        if len(trials) < 5:
            return None
        regret = RegretBoundEvaluator().evaluate(trials=trials, study_direction=study.direction)
        StaticErrorEvaluator(constant=noise)  # vérifie que l'évaluateur d'erreur est disponible
        return float(regret)
    except Exception as exc:  # torch/scipy absents, matrice singulière, etc.
        log.info("Borne de regret indisponible (%s) : règle de secours.", exc.__class__.__name__)
        return None


def evaluate(study: optuna.Study, noise: float, n_params: int, min_trials: int) -> dict:
    scores = _scores(study)
    n = max(0, len(scores) - 1)  # on ne compte pas l'essai de départ (n°0)
    room = _regret_bound(study, noise)
    method = "regret-bound"
    if room is None or math.isnan(room) or math.isinf(room):
        method = "stagnation"
        window = max(8, 2 * n_params)
        if len(scores) <= window:
            room = max(noise * 3.0, 10.0) if len(scores) < 2 else max(scores) - min(scores[:1] or scores)
            room = max(room, noise * 1.5)
        else:
            best_now = max(scores)
            best_before = max(scores[:-window])
            room = best_now - best_before
    return {
        "method": method,
        "improvementRoom": round(float(room), 2),
        "noise": round(float(noise), 2),
        "minTrials": int(min_trials),
        "completedTrials": n,
        "shouldStop": bool(n >= min_trials and room < noise),
    }
