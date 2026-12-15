from fastapi.testclient import TestClient

from app import judge, scoring
from app.main import app

client = TestClient(app)


def test_keywords_all_present_passes():
    v = scoring.keyword_verdict("La capitale est Paris, en France", "paris, france")
    assert v.passed and v.score == 1.0 and v.engine == "keywords"


def test_keywords_partial_fails():
    v = scoring.keyword_verdict("Paris", "paris, france")
    assert not v.passed and v.score == 0.5


def test_no_judge_falls_back_to_keywords(monkeypatch):
    monkeypatch.setenv("JUDGE_PROVIDER", "none")
    r = client.post("/evaluate", json={"input": "Capitale ?", "actualOutput": "Paris", "expectedKeywords": "paris"})
    assert r.status_code == 200 and r.json()["engine"] == "keywords" and r.json()["passed"] is True


def test_judge_failure_falls_back_with_explanation():
    def broken():
        return object()  # un « juge » inutilisable : DeepEval va échouer
    v = scoring.evaluate("Q", "Paris", "Paris", "paris", broken)
    assert v.engine == "keywords" and "Juge indisponible" in v.reason


def test_unknown_provider_is_not_configured(monkeypatch):
    monkeypatch.setenv("JUDGE_PROVIDER", "bidon")
    try:
        judge.build_judge()
        assert False
    except judge.JudgeNotConfigured:
        pass


def test_health():
    assert client.get("/health").json()["status"] == "UP"


def test_judge_build_failure_falls_back_to_keywords():
    """Un juge mal installé (paquet manquant) ne doit pas provoquer d'erreur 500 : repli sur les mots-clés."""
    from app import scoring

    def broken():
        raise RuntimeError("paquet manquant")

    v = scoring.evaluate("Q ?", "Paris", "Paris", "Paris", broken)
    assert v.engine == "keywords" and v.passed
    assert "Juge indisponible" in v.reason
