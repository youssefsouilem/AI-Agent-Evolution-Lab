"""Notation d'une réponse d'agent. DeepEval (GEval) si un juge est configuré, sinon mots-clés."""
from __future__ import annotations

from dataclasses import dataclass
from typing import Callable, Optional

from . import settings


@dataclass
class Verdict:
    score: float          # 0.0 à 1.0
    passed: bool
    reason: str
    engine: str           # "deepeval" ou "keywords"


def keyword_verdict(output: str, keywords: str | None) -> Verdict:
    words = [w.strip().lower() for w in (keywords or "").split(",") if w.strip()]
    if not words:
        return Verdict(0.0, False, "Aucun mot-clé attendu", "keywords")
    text = (output or "").lower()
    found = [w for w in words if w in text]
    score = len(found) / len(words)
    ok = len(found) == len(words)
    return Verdict(score, ok, f"{len(found)}/{len(words)} mots-clés présents", "keywords")


def deepeval_verdict(question: str, output: str, expected: str, judge) -> Verdict:
    from deepeval.metrics import GEval
    from deepeval.test_case import LLMTestCase, SingleTurnParams

    metric = GEval(
        name="Correction",
        criteria=("La réponse de l'agent est-elle correcte et complète par rapport à la réponse attendue ? "
                  "Pénalise les erreurs de fait et les réponses hors sujet."),
        evaluation_params=[SingleTurnParams.INPUT, SingleTurnParams.ACTUAL_OUTPUT, SingleTurnParams.EXPECTED_OUTPUT],
        model=judge,
        threshold=settings.pass_threshold(),
        async_mode=False,
    )
    case = LLMTestCase(input=question, actual_output=output, expected_output=expected)
    metric.measure(case)
    score = float(metric.score or 0.0)
    return Verdict(score, score >= settings.pass_threshold(), metric.reason or "", "deepeval")


def evaluate(question: str, output: str, expected: str, keywords: Optional[str],
             judge_factory: Callable[[], object]) -> Verdict:
    """Essaie DeepEval ; si le juge est absent ou en panne, retombe sur les mots-clés (jamais d'erreur muette)."""
    from .judge import JudgeNotConfigured
    try:
        judge = judge_factory()
    except JudgeNotConfigured:
        return keyword_verdict(output, keywords or expected)
    except Exception as e:  # juge mal configuré (paquet manquant, clé absente…) : plan B, jamais d'erreur 500
        v = keyword_verdict(output, keywords or expected)
        v.reason = f"Juge indisponible ({type(e).__name__}: {str(e)[:120]}) — repli sur les mots-clés. {v.reason}"
        return v
    try:
        return deepeval_verdict(question, output, expected, judge)
    except Exception as e:  # juge injoignable, clé invalide, etc.
        v = keyword_verdict(output, keywords or expected)
        v.reason = f"Juge indisponible ({type(e).__name__}: {str(e)[:200]}) — repli sur les mots-clés. {v.reason}"
        return v
