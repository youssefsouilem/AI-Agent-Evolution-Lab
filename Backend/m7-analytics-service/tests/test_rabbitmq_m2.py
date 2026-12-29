"""Communication asynchrone M2 -> M7 : traitement des messages de M2 (outils MCP et permissions)."""
import json

from app.services.rabbit_consumer import M2_TYPES, ensure_m2_source, save_m2_message

ALICE = {'X-Dev-User': 'alice'}


def m2_message(event_type='TOOL_EXECUTED', event_id='e-1', user='alice', **payload):
    data = {'toolId': 4, 'toolName': 'calculatrice', 'agentId': '1', 'status': 'SUCCESS', 'durationMs': 35}
    data.update(payload)
    return json.dumps({'eventId': event_id, 'eventType': event_type, 'source': 'M2',
                       'timestamp': '2026-12-29T11:00:00Z', 'userId': user, 'payload': data})


def test_message_m2_est_enregistre_pour_son_proprietaire(client, admin):
    sessions = client.app.state.sessions
    ensure_m2_source(sessions)
    assert save_m2_message(sessions, m2_message()) is True
    event = client.get('/api/history', headers=ALICE).json()[0]
    assert (event['id'], event['source'], event['type'], event['status']) == ('e-1', 'M2', 'TOOL_EXECUTED', 'SUCCESS')
    assert event['payload']['agentId'] == 1 and event['correlationId'] == 'tool:4'
    assert client.get('/api/history', headers={'X-Dev-User': 'bob'}).json() == []


def test_acces_refuse_et_adresse_du_serveur_non_gardee(client, admin):
    sessions = client.app.state.sessions
    ensure_m2_source(sessions)
    assert save_m2_message(sessions, m2_message('TOOL_ACCESS_DENIED', 'e-2', reason='AGENT_NOT_ALLOWED')) is True
    assert save_m2_message(sessions, json.dumps({'eventId': 'e-3', 'eventType': 'MCP_SERVER_REGISTERED', 'userId': 'alice',
                                                 'payload': {'serverId': 2, 'name': 'demo', 'address': 'http://secret'}})) is True
    events = {event['id']: event for event in client.get('/api/audit', headers=admin).json()}
    assert events['e-2']['status'] == 'DENIED' and events['e-2']['payload']['reason'] == 'AGENT_NOT_ALLOWED'
    assert events['e-3']['payload'] == {'serverId': 2, 'name': 'demo'} and events['e-3']['correlationId'] == 'mcp-server:2'


def test_les_six_types_de_m2_et_les_doublons(client, admin):
    sessions = client.app.state.sessions
    ensure_m2_source(sessions)
    for number, name in enumerate(M2_TYPES):
        assert save_m2_message(sessions, m2_message(name, f'e-{number}')) is True, name
    assert save_m2_message(sessions, m2_message(M2_TYPES[0], 'e-0')) is False
    assert len(client.get('/api/audit', headers=admin).json()) == 6


def test_messages_m2_invalides_sont_ignores(client, admin):
    sessions = client.app.state.sessions
    ensure_m2_source(sessions)
    assert save_m2_message(sessions, 'pas du JSON') is False
    assert save_m2_message(sessions, m2_message('AUTRE_CHOSE')) is False
    assert save_m2_message(sessions, m2_message(event_id=None)) is False
    assert client.get('/api/audit', headers=admin).json() == []
