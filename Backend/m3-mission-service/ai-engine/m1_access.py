"""Découverte M1 et identité limitée à l'appel, jamais aux checkpoints LangGraph."""
import os
from contextvars import ContextVar

import httpx

caller_authorization = ContextVar("m1_caller_authorization", default="")


def authorization():
    delegated = caller_authorization.get()
    if delegated:
        return delegated
    # Compatibilité pour un appel technique explicitement configuré, sans utilisateur.
    token = os.getenv("M1_BEARER_TOKEN", "")
    return "Bearer " + token if token else ""


def agent_url(agent_id):
    direct = os.getenv("M1_BASE_URL", "").rstrip("/")
    if direct:
        return f"{direct}/api/agents/{agent_id}/execute"
    registry = os.getenv("EUREKA_SERVER_URL", "http://localhost:8761/eureka/").rstrip("/")
    service = os.getenv("M1_SERVICE_ID", "agent-service")
    response = httpx.get(f"{registry}/apps/{service}", headers={"Accept": "application/json"}, timeout=3)
    response.raise_for_status()
    instances = response.json().get("application", {}).get("instance", [])
    if isinstance(instances, dict):
        instances = [instances]
    for instance in instances:
        port = instance.get("port", {})
        if instance.get("status") == "UP" and str(port.get("@enabled", "true")).lower() == "true":
            host = instance.get("ipAddr") or instance.get("hostName")
            if host and str(port.get("$")).isdigit():
                return f"http://{host}:{port['$']}/api/agents/{agent_id}/execute"
    raise RuntimeError("M1 n'a aucune instance UP dans Eureka")
