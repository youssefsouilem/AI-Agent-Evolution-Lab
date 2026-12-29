"""Communication asynchrone M4 -> M7 : on teste le traitement des messages (sans vrai RabbitMQ)."""
import json

from app.services.rabbit_consumer import ensure_m4_source, save_m4_message, to_message

ALICE = {'X-Dev-User': 'alice'}


def battle_message(**extra):
    return json.dumps({'type': 'BATTLE_EVALUATED', **extra, 'payload': {
        'runId': 11, 'benchmarkId': 2, 'agentVersionId': 5, 'status': 'COMPLETED', 'score': 72.5, 'errorCode': None}})


def test_message_m4_au_format_actuel_est_enregistre(client, admin):
    sessions = client.app.state.sessions
    ensure_m4_source(sessions)
    assert save_m4_message(sessions, battle_message(ownerId='alice', eventId='m4-evt-1')) is True
    history = client.get('/api/history', headers=ALICE).json()
    assert len(history) == 1 and history[0]['score'] == 72.5 and history[0]['source'] == 'M4'
    assert history[0]['id'] == 'm4-evt-1'


def test_meme_message_deux_fois_donne_un_seul_evenement(client, admin):
    sessions = client.app.state.sessions
    ensure_m4_source(sessions)
    assert save_m4_message(sessions, battle_message(ownerId='alice')) is True
    assert save_m4_message(sessions, battle_message(ownerId='alice')) is False
    assert len(client.get('/api/audit', headers=admin).json()) == 1


def test_manche_en_erreur_de_m4_devient_failed(client):
    sessions = client.app.state.sessions
    ensure_m4_source(sessions)
    raw = json.dumps({'type': 'BATTLE_EVALUATED', 'ownerId': 'alice', 'payload': {
        'runId': 12, 'benchmarkId': 2, 'agentVersionId': 5, 'status': 'ERROR', 'score': None, 'errorCode': 'M1_UNAVAILABLE'}})
    assert save_m4_message(sessions, raw) is True
    event = client.get('/api/history', headers=ALICE).json()[0]
    assert event['status'] == 'FAILED' and event['payload']['errorCode'] == 'M1_UNAVAILABLE'


def test_test_de_securite_sans_moteur_est_accepte(client):
    sessions = client.app.state.sessions
    ensure_m4_source(sessions)
    raw = json.dumps({'type': 'SAFETY_TEST_COMPLETED', 'ownerId': 'alice', 'payload': {
        'agentVersionId': 5, 'type': 'PROMPT_INJECTION', 'verdict': 'FAIL', 'errorCode': None}})
    assert save_m4_message(sessions, raw) is True
    event = client.get('/api/history', headers=ALICE).json()[0]
    assert event['verdict'] == 'FAIL' and event['payload']['type'] == 'PROMPT_INJECTION'


def test_sans_proprietaire_seul_ladmin_voit_levenement(client, admin):
    sessions = client.app.state.sessions
    ensure_m4_source(sessions)
    assert save_m4_message(sessions, battle_message()) is True
    assert client.get('/api/history', headers=ALICE).json() == []
    assert len(client.get('/api/audit', headers=admin).json()) == 1


def test_messages_invalides_ou_inconnus_sont_ignores(client, admin):
    sessions = client.app.state.sessions
    ensure_m4_source(sessions)
    assert save_m4_message(sessions, 'ceci n est pas du JSON') is False
    assert save_m4_message(sessions, json.dumps({'type': 'AUTRE_CHOSE', 'payload': {}})) is False
    assert save_m4_message(sessions, json.dumps({'type': 'BATTLE_EVALUATED', 'payload': {'runId': -1}})) is False
    assert client.get('/api/audit', headers=admin).json() == []


def test_to_message_garde_la_date_et_le_proprietaire():
    message = to_message({'type': 'BATTLE_EVALUATED', 'ownerId': 7, 'occurredAt': '2026-12-28T10:00:00Z',
                          'payload': {'runId': 1, 'benchmarkId': 1, 'agentVersionId': 1, 'status': 'COMPLETED', 'score': 50}})
    assert message.ownerId == '7' and message.occurredAt.year == 2026


def test_la_source_m4_accepte_les_deux_evenements_meme_apres_la_collecte(client, admin):
    sessions = client.app.state.sessions
    ensure_m4_source(sessions)
    with sessions() as db:
        from app.entities.models import SourceConfig
        source = db.first(SourceConfig, {'service': 'M4'})
        source.event_types = ['BENCHMARK_SNAPSHOT']  # comme apres une collecte REST seule
        db.commit()
    ensure_m4_source(sessions)
    sources = client.get('/api/sources', headers=admin).json()
    m4 = next(item for item in sources if item['service'] == 'M4')
    assert {'BATTLE_EVALUATED', 'SAFETY_TEST_COMPLETED', 'BENCHMARK_SNAPSHOT'} <= set(m4['eventTypes'])


def test_source_en_double_est_refusee_par_mongodb(client, admin):
    body = {'service': 'M2', 'endpoint': '/api/events', 'eventTypes': ['TOOL_ACCESS_GRANTED'], 'enabled': True}
    assert client.post('/api/sources', headers=admin, json=body).status_code == 201
    assert client.post('/api/sources', headers=admin, json=body).status_code == 409
