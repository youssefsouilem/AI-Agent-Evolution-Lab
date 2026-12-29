"""Communication asynchrone M5 -> M7 : traitement des messages de M5 (optimisations)."""
import json

from app.services.rabbit_consumer import M5_TYPES, ensure_m5_source, save_m5_message

ALICE = {'X-Dev-User': 'alice'}


def m5_message(**extra):
    body = {'studyId': 13, 'agentId': 1, 'userId': 'alice', 'bestTrialNumber': 5, 'score': 90.0, 'stopReason': 'MAX_TRIALS'}
    body.update(extra)
    return json.dumps(body)


def test_message_m5_est_enregistre_pour_son_proprietaire(client, admin):
    sessions = client.app.state.sessions
    ensure_m5_source(sessions)
    assert save_m5_message(sessions, m5_message(), 'OPTIMIZATION_COMPLETED', 'm5-1-100') is True
    event = client.get('/api/history', headers=ALICE).json()[0]
    assert (event['id'], event['source'], event['type']) == ('m5-1-100', 'M5', 'OPTIMIZATION_COMPLETED')
    assert event['score'] == 90.0 and event['status'] == 'COMPLETED' and event['payload']['studyId'] == 13
    assert event['correlationId'] == 'optimization:13' and 'userId' not in event['payload']
    assert client.get('/api/history', headers={'X-Dev-User': 'bob'}).json() == []


def test_meme_message_m5_deux_fois_donne_un_seul_evenement(client, admin):
    sessions = client.app.state.sessions
    ensure_m5_source(sessions)
    assert save_m5_message(sessions, m5_message(), 'OPTIMIZATION_COMPLETED', 'm5-1-100') is True
    assert save_m5_message(sessions, m5_message(), 'OPTIMIZATION_COMPLETED', 'm5-1-100') is False
    assert len(client.get('/api/audit', headers=admin).json()) == 1


def test_les_cinq_types_de_m5_sont_acceptes(client, admin):
    sessions = client.app.state.sessions
    ensure_m5_source(sessions)
    for number, name in enumerate(M5_TYPES):
        assert save_m5_message(sessions, m5_message(versionId=67), name, f'm5-{number}-100') is True, name
    events = client.get('/api/audit', headers=admin).json()
    assert len(events) == 5 and all(event['agentVersionId'] == 67 for event in events)


def test_messages_m5_invalides_sont_ignores(client, admin):
    sessions = client.app.state.sessions
    ensure_m5_source(sessions)
    assert save_m5_message(sessions, 'pas du JSON', 'OPTIMIZATION_COMPLETED', 'm5-1-100') is False
    assert save_m5_message(sessions, m5_message(), 'AUTRE_CHOSE', 'm5-1-100') is False
    assert save_m5_message(sessions, m5_message(), 'OPTIMIZATION_COMPLETED', None) is False  # sans identifiant
    assert client.get('/api/audit', headers=admin).json() == []
