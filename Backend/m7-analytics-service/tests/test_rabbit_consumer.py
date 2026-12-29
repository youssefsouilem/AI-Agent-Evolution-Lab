import json
from types import SimpleNamespace
from unittest.mock import Mock
from uuid import uuid4

import pytest
from pymongo.errors import AutoReconnect

from app.config.database import create_database, ensure_indexes
from app.config.settings import Settings
from app.entities.models import AuditEvent, KnowledgeNode, SourceConfig
from app.services.rabbit_consumer import RabbitListener, decode_event


def message():
    return dict(eventId='m3-test-creation', source='M3', type='MISSION_CREATED',
                ownerId='alice', correlationId='mission:42',
                payload={'missionId': 42, 'name': 'Validation RabbitMQ'})


def listener():
    _, sessions = create_database('mongomock://' + str(uuid4()), 'test')
    ensure_indexes(sessions)
    with sessions() as db:
        db.add(SourceConfig(service='M3', endpoint='/api/events', enabled=True,
                            event_types=['MISSION_CREATED']))
        db.commit()
    return RabbitListener(Settings(_env_file=None), sessions)


def test_redelivery_keeps_one_event_and_projects_owned_graph_before_ack():
    consumer = listener()
    channel = Mock()
    body = json.dumps(message()).encode()
    for _ in range(2):
        consumer.receive(channel, SimpleNamespace(delivery_tag=12), None, body)
    with consumer.sessions() as db:
        events = db.find(AuditEvent, {})
        assert len(events) == 1
        assert events[0].owner_id == 'alice'
        assert events[0].correlation_id == 'mission:42'
        assert db.find(KnowledgeNode, {'owner_id': 'alice'})
    assert channel.basic_ack.call_count == 2
    channel.basic_nack.assert_not_called()


@pytest.mark.parametrize('body', [b'not-json', b'[]', b'{"eventType":"MISSION_COMPLETED"}'])
def test_invalid_message_is_rejected_without_poison_message_loop(body):
    channel = Mock()
    listener().receive(channel, SimpleNamespace(delivery_tag=7), None, body)
    channel.basic_nack.assert_called_once_with(delivery_tag=7, requeue=False)
    channel.basic_ack.assert_not_called()


def test_database_failure_never_acknowledges_message():
    consumer = listener()
    consumer.sessions = Mock(side_effect=AutoReconnect('offline'))
    channel = Mock()
    with pytest.raises(AutoReconnect):
        consumer.receive(channel, SimpleNamespace(delivery_tag=1), None, json.dumps(message()).encode())
    channel.basic_ack.assert_not_called()
    channel.basic_nack.assert_not_called()


def test_execution_outbox_legacy_contract_preserves_owner():
    event = decode_event(json.dumps(dict(eventId='execution-test', schemaVersion=1,
        eventType='MISSION_COMPLETED', missionId=42, executionId=9,
        ownerId='alice', status='COMPLETED')))
    assert event.source == 'M3' and event.ownerId == 'alice'
    assert event.correlationId == 'mission:42' and event.payload['executionId'] == 9
