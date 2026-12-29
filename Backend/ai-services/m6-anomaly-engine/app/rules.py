"""Règles déterministes (source = RULE). Erreurs bloquantes => CRITICAL."""
from typing import Optional, Tuple
from . import config
from .schemas import AnomalyReason, Severity


def evaluate_rules(
    status: str,
    duration_ms: int,
    tokens_used: int,
    retry_count: int,
    max_attempts: Optional[int] = None,
    timeout_ms: Optional[int] = None,
) -> Optional[Tuple[Severity, AnomalyReason, bool]]:
    """Retourne (severity, reason, blocking) ou None si aucune règle ne se déclenche."""
    max_attempts = max_attempts or config.DEFAULT_MAX_ATTEMPTS
    timeout_ms = timeout_ms or config.DEFAULT_TIMEOUT_MS

    if status.upper() == "FAILED":
        return Severity.CRITICAL, AnomalyReason.EXECUTION_FAILURE, True
    if retry_count > max_attempts:
        return Severity.CRITICAL, AnomalyReason.EXCESSIVE_RETRIES, True
    if duration_ms > timeout_ms:
        return Severity.MINOR, AnomalyReason.HIGH_LATENCY, False
    if tokens_used > config.MAX_TOKENS_THRESHOLD:
        return Severity.MINOR, AnomalyReason.HIGH_TOKEN_USAGE, False
    return None
