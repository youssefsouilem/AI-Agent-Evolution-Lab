"""Tests du moteur Optuna de M5 : le vrai Optuna, avec une base SQLite temporaire (aucun mock).

Lancer : python -m pytest -v     (depuis Backend/ai-services/optimization-engine)
"""
import os
import tempfile
import threading

os.environ["OPTUNA_STORAGE"] = "sqlite:///" + os.path.join(tempfile.mkdtemp(), "optuna-test.db").replace("\\", "/")

from fastapi.testclient import TestClient  # noqa: E402  (l'adresse de la base doit être réglée avant l'import)

from app.main import app  # noqa: E402

client = TestClient(app)

SPACE = {
    "temperature": {"type": "float", "low": 0, "high": 1},
    "maxTokens": {"type": "int", "low": 400, "high": 2048},
    "style": {"type": "categorical", "choices": ["concise", "detaille"]},
}
DEPART = {"temperature": 0.7, "maxTokens": 400, "style": "detaille"}


def creer(study_id, seed=42, sampler="TPE"):
    r = client.post("/studies", json={"studyId": study_id, "sampler": sampler, "seed": seed,
                                      "searchSpace": SPACE, "baselineParams": DEPART})
    assert r.status_code == 201
    return r.json()


def essais(study_id, nombre):
    """Demande des essais un par un, comme M5, et renvoie leurs réglages."""
    resultats = []
    for _ in range(nombre):
        essai = client.post(f"/studies/{study_id}/ask", json={"searchSpace": SPACE}).json()
        resultats.append(essai["params"])
        r = client.post(f"/studies/{study_id}/tell", json={"trialNumber": essai["trialNumber"], "value": 50.0})
        assert r.status_code == 200
    return resultats


def test_le_premier_essai_est_le_reglage_de_depart():
    creer(1)
    assert essais(1, 1) == [DEPART]


def test_la_meme_graine_donne_les_memes_essais():
    creer(2, seed=42)
    creer(3, seed=42)
    creer(4, seed=7)
    a, b, c = essais(2, 5), essais(3, 5), essais(4, 5)
    assert a == b           # résultat reproductible
    assert a[1:] != c[1:]   # une autre graine explore autre chose


def test_une_etude_reprise_garde_ses_essais():
    creer(5)
    essais(5, 3)
    reprise = creer(5)      # M5 redémarre : il redemande la même étude
    assert reprise["resumed"] is True and reprise["trials"] == 3


def test_une_etude_supprimee_pendant_sa_creation_ne_gene_pas_la_suivante():
    """Bug corrigé le 28/12 : l'étude suivante reprenait un essai de l'étude supprimée."""
    for i in range(100, 130, 2):
        supprimer = threading.Thread(target=lambda: client.delete(f"/studies/{i}"))
        creation = threading.Thread(target=lambda: client.post("/studies", json={
            "studyId": i, "sampler": "TPE", "seed": 42,
            "searchSpace": {"temperature": SPACE["temperature"]}, "baselineParams": {"temperature": 0.1}}))
        creation.start()
        supprimer.start()
        creation.join()
        supprimer.join()
        client.delete(f"/studies/{i}")
        creer(i + 1)
        assert essais(i + 1, 1) == [DEPART]


def test_une_etude_inconnue_repond_404():
    assert client.post("/studies/9999/ask", json={"searchSpace": SPACE}).status_code == 404
