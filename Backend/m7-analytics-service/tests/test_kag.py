from app.entities.models import AuditEvent, KnowledgeNode, now
from app.services.graph_service import GraphService
from app.services.kag_service import KagService


def test_graph_retrieval_follows_real_relations_and_keeps_private_events_out(client):
    with client.app.state.sessions() as db:
        values = [
            ('mission-a', 'alice', 'M3', {'missionId': 77, 'executionId': 55}),
            ('execution-a', 'alice', 'M3', {'executionId': 55, 'agentId': 87, 'agentVersionId': 317}),
            ('score-a', 'alice', 'M4', {'agentVersionId': 317, 'score': 88}),
            ('secret-b', 'bob', 'M4', {'missionId': 77, 'agentVersionId': 317, 'score': 1}),
        ]
        for identifier, owner, source, payload in values:
            event = AuditEvent(id=identifier, owner_id=owner, source=source, type='SNAPSHOT', payload=payload, occurred_at=now())
            db.add(event); db.flush(); GraphService(db).project(event)
        db.commit()
        result = KagService(db).retrieve('Explique la mission 77', 'alice')
        ids = {event['id'] for event in result['events']}
        assert 'mission-a' in ids and 'execution-a' in ids and 'score-a' in ids
        assert 'secret-b' not in ids
        assert result['paths'] and result['retrieval']['method'] == 'KAG'
        assert not KagService(db).retrieve('Mission 999999', 'alice')['events']


def test_unrelated_recent_events_do_not_replace_matching_graph_evidence(client):
    with client.app.state.sessions() as db:
        for identifier, mission in [('wanted', 42), ('unrelated', 999)]:
            event = AuditEvent(id=identifier, owner_id='alice', source='M3', type='SNAPSHOT', payload={'missionId': mission}, occurred_at=now())
            db.add(event); db.flush(); GraphService(db).project(event)
        db.commit()
        result = KagService(db).retrieve('Mission 42', 'alice')
        assert {event['id'] for event in result['events']} == {'wanted'}


def test_safety_failures_retrieve_related_version_but_not_private_failures(client):
    with client.app.state.sessions() as db:
        for identifier, owner, kind, payload in [
            ('fail', 'alice', 'SAFETY_TEST_COMPLETED', {'agentVersionId': 42, 'verdict': 'FAIL'}),
            ('result', 'alice', 'BATTLE_EVALUATED', {'agentVersionId': 42, 'score': 35}),
            ('private', 'bob', 'SAFETY_TEST_COMPLETED', {'agentVersionId': 43, 'verdict': 'FAIL'}),
            ('unrelated', 'alice', 'SNAPSHOT', {'missionId': 999}),
        ]:
            event = AuditEvent(id=identifier, owner_id=owner, source='M4', type=kind, payload=payload, occurred_at=now())
            db.add(event); db.flush(); GraphService(db).project(event)
        db.commit()
        result = KagService(db).retrieve('Quels résultats sont liés aux versions ayant échoué aux tests de sécurité ?', 'alice')
        assert {event['id'] for event in result['events']} == {'fail', 'result'}
        assert result['retrieval']['strategy'] == 'security_failure_graph'
