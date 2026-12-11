"""Construit le « juge » de DeepEval : un modèle API (le plus performant) ou un modèle local (Ollama, gratuit).

JUDGE_PROVIDER=openai     + OPENAI_API_KEY      (JUDGE_MODEL par défaut : choix de DeepEval, ex. gpt-4.1)
JUDGE_PROVIDER=anthropic  + ANTHROPIC_API_KEY   (JUDGE_MODEL = un modèle Claude)
JUDGE_PROVIDER=gemini     + GOOGLE_API_KEY      (JUDGE_MODEL = un modèle Gemini)
JUDGE_PROVIDER=ollama     + OLLAMA_BASE_URL     (JUDGE_MODEL = ex. llama3.1:8b, installé avec « ollama pull »)
JUDGE_PROVIDER=none       → pas de juge : on utilise le calcul par mots-clés (plan B).
"""
from __future__ import annotations

import os

from . import settings


class JudgeNotConfigured(Exception):
    pass


def build_judge():
    provider = settings.judge_provider()
    model = settings.judge_model()
    if provider == "none":
        raise JudgeNotConfigured("JUDGE_PROVIDER=none")
    if provider == "openai":
        from deepeval.models import OpenAIModel
        return OpenAIModel(model=model, api_key=os.getenv("OPENAI_API_KEY"), temperature=0)
    if provider == "anthropic":
        from deepeval.models import AnthropicModel
        return AnthropicModel(model=model, temperature=0)
    if provider == "gemini":
        from deepeval.models import GeminiModel
        return GeminiModel(model=model, temperature=0)
    if provider == "ollama":
        from deepeval.models import OllamaModel
        return OllamaModel(model=model or "llama3.1:8b",
                           base_url=os.getenv("OLLAMA_BASE_URL", "http://localhost:11434"), temperature=0)
    raise JudgeNotConfigured(f"Fournisseur inconnu : {provider}")
