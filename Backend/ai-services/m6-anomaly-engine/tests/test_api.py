import subprocess
import sys
from pathlib import Path

import pytest
from fastapi.testclient import TestClient

ROOT = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(ROOT))


@pytest.fixture(scope="module")
def client():
    subprocess.run([sys.executable, "training/generate_dataset.py"], cwd=ROOT, check=True)
    subprocess.run([sys.executable, "training/train.py"], cwd=ROOT, check=True)
    from app.main import app
    with TestClient(app) as c:
        yield c


def detect(client, **kw):
    body = {"executionId": 1, "durationMs": 2400, "tokensUsed": 850,
            "retryCount": 0, "status": "COMPLETED"}
    body.update(kw)
    return client.post("/detect", json=body).json()


def test_health(client):
    assert client.get("/health").json()["modelLoaded"] is True


def test_normal(client):
    r = detect(client)
    assert r["severity"] == "NONE" and r["blocking"] is False


def test_failed_is_critical_rule(client):
    r = detect(client, status="FAILED")
    assert r["severity"] == "CRITICAL" and r["reason"] == "EXECUTION_FAILURE"
    assert r["blocking"] is True and r["source"] == "RULE"


def test_excessive_retries(client):
    r = detect(client, retryCount=5)
    assert r["reason"] == "EXCESSIVE_RETRIES" and r["blocking"] is True


def test_high_latency_rule(client):
    r = detect(client, durationMs=15000)
    assert r["severity"] == "MINOR" and r["reason"] == "HIGH_LATENCY"


def test_statistical_outlier_not_blocking(client):
    r = detect(client, durationMs=9500, tokensUsed=3500, retryCount=3)
    assert r["severity"] == "MINOR" and r["blocking"] is False
    assert r["source"] == "ISOLATION_FOREST"


def test_score_endpoint(client):
    r = client.post("/score", json={"durationMs": 2400, "tokensUsed": 850, "retryCount": 0})
    assert r.status_code == 200 and r.json()["outlier"] is False
