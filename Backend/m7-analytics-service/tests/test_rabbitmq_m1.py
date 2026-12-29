"""Communication asynchrone M1 -> M7 : on teste le traitement des messages de M1 (sans vrai RabbitMQ)."""
import json

from app.services.rabbit_consumer import ensure_m1_source, save_m1_message, to_message_m1

ALICE = {'X-Dev-User': 'alice'}
ID1 = '0b6c7a64-1f0e-4f55-9d3e-1d3f0c8a1111'
ID2 = '0b6c7a64-1f0e-4f55-9d3e-1d3f0c8a2222'


def m1_message(**extra):
    body = {'eventId': ID1, 'eventType': 'AGENT_EXECUTED', 'producer': 'agent-service',
            'occurredAt': '2026-12-28T22:00:00Z', 'agentId': 1, 'agentVersionId': 2, 'executionId': 9,
            'status': 'SUCCEEDED', 'durationMs': 420, 'totalTokens': 31, 'toolCallCount': 0, 'errorCode': None,
            'event': 'AGENT_EXECUTED', 'source': 'agent-service', 'actorId': 'alice', 'actorRole': 'USER'}
    body.update(extra)
    return json.dumps(body)


def test_message_m1_est_enregistre_pour_son_proprietaire(client, admin):
    sessions = client.app.state.sessions
    ensure_m1_source(sessions)
    assert save_m1_message(sessions, m1_message()) is True
    history = client.get('/api/history', headers=ALICE).json()
    assert len(history) == 1 and history[0]['source'] == 'M1' and history[0]['type'] == 'AGENT_EXECUTED'
    assert history[0]['id'] == ID1 and history[0]['agentVersionId'] == 2 and history[0]['executionId'] == 9
    assert history[0]['payload']['durationMs'] == 420 and 'event' not in history[0]['payload']


def test_meme_message_m1_deux_fois_donne_un_seul_evenement(client, admin):
    sessions = client.app.state.sessions
    ensure_m1_source(sessions)
    assert save_m1_message(sessions, m1_message()) is True
    assert save_m1_message(sessions, m1_message()) is False
    assert len(client.get('/api/audit', headers=admin).json()) == 1


def test_les_cinq_types_de_m1_sont_acceptes(client, admin):
    sessions = client.app.state.sessions
    ensure_m1_source(sessions)
    types = ['AGENT_CREATED', 'AGENT_UPDATED', 'AGENT_DELETED', 'AGENT_EXECUTED', 'AGENT_EXECUTION_FAILED']
    for number, name in enumerate(types):
        raw = m1_message(eventId=f'0b6c7a64-1f0e-4f55-9d3e-1d3f0c8a30{number:02d}', eventType=name)
        assert save_m1_message(sessions, raw) is True, name
    assert len(client.get('/api/audit', headers=admin).json()) == 5


def test_sans_actor_seul_ladmin_voit_levenement_m1(client, admin):
    sessions = client.app.state.sessions
    ensure_m1_source(sessions)
    assert save_m1_message(sessions, m1_message(eventId=ID2, actorId=None)) is True
    assert client.get('/api/history', headers=ALICE).json() == []
    assert len(client.get('/api/audit', headers=admin).json()) == 1


def test_messages_m1_invalides_ou_inconnus_sont_ignores(client, admin):
    sessions = client.app.state.sessions
    ensure_m1_source(sessions)
    assert save_m1_message(sessions, 'pas du JSON') is False
    assert save_m1_message(sessions, m1_message(eventType='AUTRE_CHOSE')) is False
    assert save_m1_message(sessions, json.dumps({'eventType': 'AGENT_CREATED'})) is False  # sans eventId
    assert client.get('/api/audit', headers=admin).json() == []


def test_to_message_m1_garde_la_date_et_le_proprietaire():
    message = to_message_m1(json.loads(m1_message(actorId='7')))
    assert message.source == 'M1' and message.ownerId == '7' and message.occurredAt.year == 2026
    assert message.eventId == ID1


def test_la_source_m1_est_declaree_sans_perdre_les_autres_types(client, admin):
    sessions = client.app.state.sessions
    ensure_m1_source(sessions)
    ensure_m1_source(sessions)
    m1 = [item for item in client.get('/api/sources', headers=admin).json() if item['service'] == 'M1']
    assert len(m1) == 1 and 'AGENT_EXECUTION_FAILED' in m1[0]['eventTypes']


def test_m7_se_lie_a_lexchange_de_m1(client):
    from unittest.mock import Mock
    from app.config.settings import Settings
    from app.services.rabbit_consumer import RabbitListener
    channel = Mock()
    consumer = RabbitListener(Settings(_env_file=None), client.app.state.sessions)
    consumer.configure(channel)
    channel.queue_bind.assert_any_call(queue='m7.agent.events', exchange='agent.events', routing_key='agent.#')
    channel.basic_consume.assert_any_call(queue='m7.agent.events', on_message_callback=consumer.receive, auto_ack=False)


def test_message_m1_recu_est_persiste_avant_ack(client):
    from unittest.mock import Mock
    from types import SimpleNamespace
    from app.config.settings import Settings
    from app.services.rabbit_consumer import RabbitListener
    sessions = client.app.state.sessions
    ensure_m1_source(sessions)
    channel = Mock()
    def acknowledge(**kwargs):
        assert any(event['source'] == 'M1' for event in client.get('/api/history', headers=ALICE).json())
    channel.basic_ack.side_effect = acknowledge
    RabbitListener(Settings(_env_file=None), sessions).receive(channel, SimpleNamespace(delivery_tag=1), None, m1_message())
    channel.basic_ack.assert_called_once_with(delivery_tag=1)
    channel.basic_nack.assert_not_called()


def test_message_m1_encode_deux_fois_est_lu(client, admin):
    """M1 envoie un texte JSON via un convertisseur JSON : le corps arrive comme une chaine JSON entre guillemets."""
    sessions = client.app.state.sessions
    ensure_m1_source(sessions)
    assert save_m1_message(sessions, json.dumps(m1_message())) is True
    assert client.get('/api/history', headers=ALICE).json()[0]['source'] == 'M1'
