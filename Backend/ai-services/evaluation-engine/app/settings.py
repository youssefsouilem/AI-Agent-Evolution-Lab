"""Réglages lus dans les variables d'environnement (ou un fichier .env chargé par l'utilisateur)."""
import os


def judge_provider() -> str:
    """none | openai | anthropic | gemini | ollama"""
    return os.getenv("JUDGE_PROVIDER", "none").strip().lower()


def judge_model() -> str | None:
    return os.getenv("JUDGE_MODEL") or None


def pass_threshold() -> float:
    return float(os.getenv("PASS_THRESHOLD", "0.6"))
