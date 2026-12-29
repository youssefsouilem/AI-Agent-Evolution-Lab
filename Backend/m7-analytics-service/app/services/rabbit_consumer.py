"""Durable audit subscription. Acknowledge only after MongoDB persistence."""
import json
import logging
import threading
from contextlib import suppress
from datetime import datetime, timezone

import pika
from pydantic import ValidationError
from pymongo.errors import PyMongoError

from app.dto.schemas import EventMessage
from app.entities.models import SourceConfig
from app.exceptions.handlers import AppError
from app.services.event_service import EventService

logger = logging.getLogger(__name__)


M4_TYPES = ['BATTLE_EVALUATED', 'SAFETY_TEST_COMPLETED']
M1_TYPES = ['AGENT_CREATED', 'AGENT_UPDATED', 'AGENT_DELETED', 'AGENT_EXECUTED', 'AGENT_EXECUTION_FAILED']
M1_FIELDS = ('agentId', 'agentVersionId', 'executionId', 'status', 'durationMs', 'promptTokens',
             'completionTokens', 'totalTokens', 'toolCallCount', 'errorCode', 'actorRole', 'reason')
M2_TYPES = ['MCP_SERVER_REGISTERED', 'MCP_SERVER_DELETED', 'TOOLS_DISCOVERED', 'TOOL_PERMISSIONS_UPDATED',
            'TOOL_ACCESS_DENIED', 'TOOL_EXECUTED']
M2_FIELDS = ('toolId', 'toolName', 'agentId', 'status', 'durationMs', 'reason', 'allowedAgents', 'serverId', 'serverName',
             'name', 'toolCount')   # l'adresse du serveur MCP n'est pas gardee
M5_TYPES = ['OPTIMIZATION_CREATED', 'OPTIMIZATION_COMPLETED', 'OPTIMIZATION_FAILED', 'OPTIMIZATION_CANCELLED',
            'OPTIMIZATION_APPLIED']
M5_FIELDS = ('studyId', 'name', 'agentId', 'benchmarkId', 'bestTrialNumber', 'score', 'stopReason', 'reason', 'activated')
BATTLE_FIELDS = ('runId', 'benchmarkId', 'agentVersionId', 'status', 'score', 'errorCode')
M6_TYPES = ['ANOMALY_DETECTED']
SAFETY_FIELDS = ('agentVersionId', 'type', 'verdict', 'errorCode', 'engine')


def _date(value):
    try:
        parsed = datetime.fromisoformat(str(value).replace('Z', '+00:00'))
        return parsed if parsed.tzinfo else parsed.replace(tzinfo=timezone.utc)
    except (TypeError, ValueError):
        return datetime.now(timezone.utc)


def to_message(body):
    """Message JSON de M4 -> EventMessage (None si ce n'est pas un evenement M4 connu)."""
    if not isinstance(body, dict) or body.get('type') not in M4_TYPES:
        return None
    payload = dict(body.get('payload') or {})
    if body['type'] == 'BATTLE_EVALUATED':
        if payload.get('status') == 'ERROR':       # M4 dit ERROR, le contrat de M7 dit FAILED
            payload['status'] = 'FAILED'
        payload = {key: payload.get(key) for key in BATTLE_FIELDS}
    else:
        payload.setdefault('engine', 'm4-safety')  # M4 n'envoie pas le moteur : valeur par defaut
        payload = {key: payload.get(key) for key in SAFETY_FIELDS}
    owner = body.get('ownerId') or body.get('payload', {}).get('ownerId')
    return EventMessage(type=body['type'], source='M4', payload=payload, eventId=body.get('eventId'),
                        ownerId=str(owner) if owner else None, correlationId=body.get('correlationId'),
                        occurredAt=_date(body.get('occurredAt')))


def to_message_m1(body):
    """Message JSON de M1 -> EventMessage (None si ce n'est pas un evenement M1 connu).

    M1 envoie un JSON plat : eventId, eventType, agentId, actorId... L'utilisateur qui a declenche
    l'evenement (actorId) devient le proprietaire ; sans actorId, seul un ADMIN voit l'evenement.
    """
    if not isinstance(body, dict) or body.get('eventType') not in M1_TYPES or not body.get('eventId'):
        return None
    payload = {key: body[key] for key in M1_FIELDS if body.get(key) is not None}
    owner = body.get('actorId')
    return EventMessage(type=body['eventType'], source='M1', payload=payload, eventId=str(body['eventId']),
                        ownerId=str(owner) if owner else None,
                        occurredAt=_date(body.get('occurredAt') or body.get('timestamp')))


def to_message_m2(body):
    """Message JSON de M2 -> EventMessage (None si ce n'est pas un evenement M2 connu).

    userId = utilisateur connecte dans M2, il devient le proprietaire ; sans userId, seul un ADMIN voit l'evenement.
    """
    if not isinstance(body, dict) or body.get('eventType') not in M2_TYPES or not body.get('eventId'):
        return None
    data = body.get('payload') or {}
    payload = {key: data[key] for key in M2_FIELDS if data.get(key) is not None}
    if body['eventType'] == 'TOOL_ACCESS_DENIED':
        payload['status'] = 'DENIED'
    if str(payload.get('agentId', '')).isdigit():   # M2 envoie "1", M1 et M5 envoient 1 : meme valeur partout
        payload['agentId'] = int(payload['agentId'])
    subject = f"tool:{payload['toolId']}" if 'toolId' in payload else f"mcp-server:{payload.get('serverId')}"
    owner = body.get('userId')
    return EventMessage(type=body['eventType'], source='M2', payload=payload, eventId=str(body['eventId']),
                        ownerId=str(owner) if owner else None, correlationId=subject, occurredAt=_date(body.get('timestamp')))


def to_message_m5(body, event_type, event_id):
    """Message JSON de M5 -> EventMessage (None si ce n'est pas un evenement M5 connu ou s'il n'a pas d'identifiant).

    M5 envoie un JSON plat (studyId, agentId, userId...). userId = proprietaire ; sans userId, seul un ADMIN voit l'evenement.
    """
    if not isinstance(body, dict) or event_type not in M5_TYPES or not event_id or body.get('studyId') is None:
        return None
    payload = {key: body[key] for key in M5_FIELDS if body.get(key) is not None}
    payload['status'] = event_type.removeprefix('OPTIMIZATION_')
    if body.get('versionId') is not None:      # version creee dans M1 par M5
        payload['agentVersionId'] = body['versionId']
    owner = body.get('userId')
    return EventMessage(type=event_type, source='M5', payload=payload, eventId=str(event_id),
                        ownerId=str(owner) if owner else None, correlationId=f"optimization:{body['studyId']}",
                        occurredAt=_date(body.get('occurredAt')))


def to_message_m6(body):
    """Message JSON de M6 -> EventMessage (None si ce n'est pas un evenement M6 connu).

    M6 ne connait pas l'utilisateur de la mission : seul un ADMIN voit l'evenement.
    """
    if (not isinstance(body, dict) or body.get('producer') != 'M6'
            or body.get('eventType') not in M6_TYPES or not body.get('eventId')):
        return None
    return EventMessage(type=body['eventType'], source='M6', payload=body.get('payload') or {},
                        eventId=str(body['eventId']), correlationId=body.get('correlationId'),
                        occurredAt=_date(body.get('occurredAt')))


def _save(sessions, raw, convert, origin) -> bool:
    """True si un nouvel evenement a ete enregistre. Un message invalide est ignore (jamais rejoue)."""
    try:
        body = json.loads(raw)
        if isinstance(body, str):          # M1 : son convertisseur JSON encode une 2e fois le texte deja en JSON
            body = json.loads(body)
        message = convert(body)
        if message is None:
            logger.warning('message %s ignore : format inconnu', origin)
            return False
        with sessions() as db:
            _, created = EventService(db).ingest(message)
            db.commit()
        return created
    except (ValueError, ValidationError, AppError) as error:
        logger.warning('message %s ignore : %s', origin, getattr(error, 'detail', None) or type(error).__name__)
        return False


def save_m4_message(sessions, raw) -> bool:
    return _save(sessions, raw, to_message, 'M4')


def save_m1_message(sessions, raw) -> bool:
    return _save(sessions, raw, to_message_m1, 'M1')


def save_m2_message(sessions, raw) -> bool:
    return _save(sessions, raw, to_message_m2, 'M2')


def save_m5_message(sessions, raw, event_type, event_id) -> bool:
    return _save(sessions, raw, lambda body: to_message_m5(body, event_type, event_id), 'M5')


def _ensure_source(sessions, service, types):
    """M7 n'accepte que les sources declarees : on s'assure que le module peut envoyer ses evenements."""
    with sessions() as db:
        source = db.first(SourceConfig, {'service': service})
        if source is None:
            db.add(SourceConfig(service=service, endpoint='/api/events', event_types=list(types), enabled=True))
        else:
            source.event_types = sorted(set(source.event_types) | set(types))
        db.commit()


def ensure_m4_source(sessions):
    _ensure_source(sessions, 'M4', M4_TYPES)


def ensure_m1_source(sessions):
    _ensure_source(sessions, 'M1', M1_TYPES)


def ensure_m2_source(sessions):
    _ensure_source(sessions, 'M2', M2_TYPES)


def ensure_m5_source(sessions):
    _ensure_source(sessions, 'M5', M5_TYPES)


def ensure_m6_source(sessions):
    _ensure_source(sessions, 'M6', M6_TYPES)




def decode_event(body, event_type=None, event_id=None):
    value = json.loads(body)
    if isinstance(value, str):
        value = json.loads(value)
    if not isinstance(value, dict):
        raise ValueError('Un événement doit être un objet JSON.')
    for converted in (to_message_m1(value), to_message_m2(value), to_message_m6(value),
                      to_message_m5(value, event_type, event_id), to_message(value)):
        if converted is not None:
            return converted
    # Compatibility with M3 execution outbox v1; creation uses the shared envelope.
    if 'eventType' in value and 'type' not in value:
        if not value.get('eventId') or not value.get('missionId'):
            raise ValueError('Événement M3 incomplet.')
        value = dict(eventId=value['eventId'], source='M3', type=value['eventType'],
                     occurredAt=value.get('occurredAt'),
                     ownerId=value.get('ownerId'),
                     correlationId=f"mission:{value['missionId']}",
                     payload={k: v for k, v in value.items()
                              if k not in {'eventId', 'eventType', 'occurredAt', 'schemaVersion', 'ownerId'}})
    return EventMessage.model_validate(value)


class RabbitListener:
    def __init__(self, settings, sessions):
        self.settings, self.sessions = settings, sessions
        self.stopping = threading.Event()
        self.connection = None
        self.thread = None
        self.connected = False

    def start(self):
        with self.sessions() as db:
            source = db.first(SourceConfig, {'service': 'M3'})
            if not source:
                db.add(SourceConfig(service='M3', endpoint='/api/events', enabled=True,
                                    event_types=['MISSION_CREATED', 'MISSION_COMPLETED', 'MISSION_FAILED',
                                                 'MISSION_CANCELLED', 'MISSION_SNAPSHOT',
                                                 'EXECUTION_SNAPSHOT', 'EXECUTION_AGENT_SNAPSHOT']))
            elif source.enabled:
                source.event_types = sorted(set(source.event_types) | {
                    'MISSION_CREATED', 'MISSION_COMPLETED', 'MISSION_FAILED', 'MISSION_CANCELLED'})
            db.commit()
        for ensure in (ensure_m1_source, ensure_m2_source, ensure_m4_source, ensure_m5_source, ensure_m6_source):
            ensure(self.sessions)
        self.thread = threading.Thread(target=self.run, name='m7-rabbit', daemon=True)
        self.thread.start()

    def configure(self, channel):
        s = self.settings
        channel.exchange_declare(exchange='m7.dead', exchange_type='fanout', durable=True)
        channel.queue_declare(queue='m7.dead', durable=True)
        channel.queue_bind(queue='m7.dead', exchange='m7.dead')
        for exchange, queue, key in [
            (s.rabbitmq_mission_exchange, s.rabbitmq_mission_queue, s.rabbitmq_mission_routing_key),
            (s.rabbitmq_agent_exchange, s.rabbitmq_agent_queue, s.rabbitmq_agent_routing_key),
            (s.rabbitmq_tool_exchange, s.rabbitmq_tool_queue, "#"),
            (s.rabbitmq_optimization_exchange, s.rabbitmq_optimization_queue, "#"),
            (s.rabbitmq_exchange, s.rabbitmq_queue, "anomaly.#"),
        ]:
            channel.exchange_declare(exchange=exchange, exchange_type='topic', durable=True)
            # Existing M2/M5 queues were created without dead-letter arguments.
            arguments = ({'x-dead-letter-exchange': 'm7.dead'}
                         if queue in {s.rabbitmq_mission_queue, s.rabbitmq_agent_queue} else {})
            if queue == s.rabbitmq_queue:   # memes reglages que RabbitMQConfig dans M6
                arguments = {'x-dead-letter-exchange': s.rabbitmq_dead_letter_exchange,
                             'x-dead-letter-routing-key': s.rabbitmq_dead_letter_queue}
            channel.queue_declare(queue=queue, durable=True, arguments=arguments)
            channel.queue_bind(queue=queue, exchange=exchange, routing_key=key)
            channel.basic_consume(queue=queue, on_message_callback=self.receive, auto_ack=False)
        for queue in filter(None, (q.strip() for q in s.rabbitmq_queues.split(','))):
            channel.queue_declare(queue=queue, durable=True)
            channel.basic_consume(queue=queue, on_message_callback=self.receive, auto_ack=False)
        channel.basic_qos(prefetch_count=1)

    def receive(self, channel, method, properties, body):
        try:
            event = decode_event(body, getattr(method, 'routing_key', None),
                                 getattr(properties, 'message_id', None))
            with self.sessions() as db:
                EventService(db).ingest(event)
                db.commit()
        except (ValueError, ValidationError, AppError):
            logger.warning('RabbitMQ: événement invalide ou source non autorisée; rejet sans réinsertion.')
            channel.basic_nack(delivery_tag=method.delivery_tag, requeue=False)
        except PyMongoError:
            # Reconnect with backoff; the unacknowledged message is automatically requeued.
            raise
        else:
            channel.basic_ack(delivery_tag=method.delivery_tag)

    def run(self):
        s = self.settings
        while not self.stopping.is_set():
            try:
                self.connection = pika.BlockingConnection(pika.ConnectionParameters(
                    host=s.rabbitmq_host, port=s.rabbitmq_port,
                    credentials=pika.PlainCredentials(s.rabbitmq_user, s.rabbitmq_password.get_secret_value()),
                    heartbeat=30, blocked_connection_timeout=10, socket_timeout=5))
                channel = self.connection.channel()
                self.configure(channel)
                self.connected = True
                logger.info('RabbitMQ: abonnements M7 actifs, dont %s.', s.rabbitmq_mission_queue)
                while not self.stopping.is_set() and self.connection.is_open:
                    self.connection.process_data_events(time_limit=1)
            except Exception as error:
                logger.warning('RabbitMQ: connexion/traitement interrompu (%s), nouvelle tentative.', type(error).__name__)
            finally:
                self.connected = False
                if self.connection and self.connection.is_open:
                    with suppress(Exception):
                        self.connection.close()
            self.stopping.wait(5)

    def stop(self):
        self.stopping.set()
        if self.thread:
            self.thread.join(timeout=8)
