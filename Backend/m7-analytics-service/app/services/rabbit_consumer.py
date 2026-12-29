"""Communication asynchrone M4 -> M7, M1 -> M7, M2 -> M7 et M5 -> M7 : M7 ecoute RabbitMQ et range chaque evenement dans MongoDB.

M1 : M7 cree sa propre file liee a l'exchange `agent.events` de M1 (cles agent.#). M1 n'est pas modifie.
M2 : meme principe avec l'exchange `m2.events` (outils MCP). Le message contient eventId, eventType, userId et payload.
M5 : meme principe avec l'exchange `m5.events`. La cle de routage donne le type, le messageId donne l'eventId.
M4 ne change pas son format : {"type": "BATTLE_EVALUATED" | "SAFETY_TEST_COMPLETED", "payload": {...}}.
Les champs facultatifs eventId, ownerId, correlationId, occurredAt sont lus s'ils sont presents.
La collecte REST des autres modules continue en parallele. Active avec RABBITMQ_ENABLED=true.
"""
import json
import logging
import threading
from datetime import datetime, timezone

from pydantic import ValidationError

from app.dto.schemas import EventMessage
from app.entities.models import SourceConfig
from app.exceptions.handlers import AppError
from app.services.event_service import EventService

log = logging.getLogger('m7.rabbitmq')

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


def _save(sessions, raw, convert, origin) -> bool:
    """True si un nouvel evenement a ete enregistre. Un message invalide est ignore (jamais rejoue)."""
    try:
        body = json.loads(raw)
        if isinstance(body, str):          # M1 : son convertisseur JSON encode une 2e fois le texte deja en JSON
            body = json.loads(body)
        message = convert(body)
        if message is None:
            log.warning('message %s ignore : format inconnu', origin)
            return False
        with sessions() as db:
            _, created = EventService(db).ingest(message)
            db.commit()
        return created
    except (ValueError, ValidationError, AppError) as error:
        log.warning('message %s ignore : %s', origin, getattr(error, 'detail', None) or type(error).__name__)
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


class RabbitListener:
    def __init__(self, settings, sessions):
        self.settings, self.sessions = settings, sessions
        self._stop = threading.Event()
        self._thread = None

    def start(self):
        for ensure, name in ((ensure_m4_source, 'M4'), (ensure_m1_source, 'M1'), (ensure_m2_source, 'M2'),
                             (ensure_m5_source, 'M5')):
            try:
                ensure(self.sessions)
            except Exception:
                log.exception('source %s non declaree', name)
        self._thread = threading.Thread(target=self._run, daemon=True, name='m7-rabbitmq')
        self._thread.start()

    def stop(self):
        self._stop.set()

    def _run(self):
        import pika
        credentials = pika.PlainCredentials(self.settings.rabbitmq_user, self.settings.rabbitmq_password.get_secret_value())
        queues = [name.strip() for name in self.settings.rabbitmq_queues.split(',') if name.strip()]

        def on_message(channel, method, _properties, body):
            created = save_m4_message(self.sessions, body)
            log.info('message RabbitMQ %s', 'enregistre' if created else 'ignore')
            channel.basic_ack(delivery_tag=method.delivery_tag)

        def on_message_m1(channel, method, _properties, body):
            created = save_m1_message(self.sessions, body)
            log.info('message RabbitMQ M1 %s', 'enregistre' if created else 'ignore')
            channel.basic_ack(delivery_tag=method.delivery_tag)

        def on_message_m2(channel, method, _properties, body):
            created = save_m2_message(self.sessions, body)
            log.info('message RabbitMQ M2 %s', 'enregistre' if created else 'ignore')
            channel.basic_ack(delivery_tag=method.delivery_tag)

        def on_message_m5(channel, method, properties, body):
            created = save_m5_message(self.sessions, body, method.routing_key, properties.message_id)
            log.info('message RabbitMQ M5 %s', 'enregistre' if created else 'ignore')
            channel.basic_ack(delivery_tag=method.delivery_tag)

        while not self._stop.is_set():
            try:
                connection = pika.BlockingConnection(pika.ConnectionParameters(
                    self.settings.rabbitmq_host, self.settings.rabbitmq_port, credentials=credentials))
                channel = connection.channel()
                for name in queues:
                    channel.queue_declare(queue=name, durable=True)
                    channel.basic_consume(name, on_message)
                log.info('ecoute RabbitMQ : %s', ', '.join(queues))
                self._listen_m1(pika, connection, on_message_m1)
                self._listen_m2(pika, connection, on_message_m2)
                self._listen_m5(pika, connection, on_message_m5)
                while not self._stop.is_set():
                    connection.process_data_events(time_limit=1)
                connection.close()
            except Exception as error:
                log.warning('RabbitMQ indisponible (%s), nouvel essai dans 5 s', type(error).__name__)
                self._stop.wait(5)

    def _listen_m1(self, pika, connection, on_message_m1):
        """File propre a M7, liee a l'exchange de M1. Canal separe : un probleme ici ne coupe pas l'ecoute de M4."""
        settings = self.settings
        channel = connection.channel()
        try:
            channel.exchange_declare(exchange=settings.rabbitmq_agent_exchange, exchange_type='topic', durable=True)
            channel.queue_declare(queue=settings.rabbitmq_agent_queue, durable=True)
            channel.queue_bind(queue=settings.rabbitmq_agent_queue, exchange=settings.rabbitmq_agent_exchange,
                               routing_key=settings.rabbitmq_agent_routing_key)
            channel.basic_consume(settings.rabbitmq_agent_queue, on_message_m1)
            log.info('ecoute RabbitMQ M1 : exchange %s -> file %s', settings.rabbitmq_agent_exchange,
                     settings.rabbitmq_agent_queue)
        except pika.exceptions.AMQPError as error:
            log.warning('ecoute M1 impossible (%s) : M4 continue de fonctionner', type(error).__name__)

    def _listen_m2(self, pika, connection, on_message_m2):
        """File propre a M7, liee a l'exchange de M2 (tous les evenements des outils MCP). Canal separe, comme pour M1."""
        settings = self.settings
        channel = connection.channel()
        try:
            channel.exchange_declare(exchange=settings.rabbitmq_tool_exchange, exchange_type='topic', durable=True)
            channel.queue_declare(queue=settings.rabbitmq_tool_queue, durable=True)
            channel.queue_bind(queue=settings.rabbitmq_tool_queue, exchange=settings.rabbitmq_tool_exchange, routing_key='#')
            channel.basic_consume(settings.rabbitmq_tool_queue, on_message_m2)
            log.info('ecoute RabbitMQ M2 : exchange %s -> file %s', settings.rabbitmq_tool_exchange,
                     settings.rabbitmq_tool_queue)
        except pika.exceptions.AMQPError as error:
            log.warning('ecoute M2 impossible (%s) : les autres ecoutes continuent', type(error).__name__)

    def _listen_m5(self, pika, connection, on_message_m5):
        """File propre a M7, liee a l'exchange de M5 (tous les evenements d'optimisation). Canal separe, comme pour M1."""
        settings = self.settings
        channel = connection.channel()
        try:
            channel.exchange_declare(exchange=settings.rabbitmq_optimization_exchange, exchange_type='topic', durable=True)
            channel.queue_declare(queue=settings.rabbitmq_optimization_queue, durable=True)
            channel.queue_bind(queue=settings.rabbitmq_optimization_queue,
                               exchange=settings.rabbitmq_optimization_exchange, routing_key='#')
            channel.basic_consume(settings.rabbitmq_optimization_queue, on_message_m5)
            log.info('ecoute RabbitMQ M5 : exchange %s -> file %s', settings.rabbitmq_optimization_exchange,
                     settings.rabbitmq_optimization_queue)
        except pika.exceptions.AMQPError as error:
            log.warning('ecoute M5 impossible (%s) : les autres ecoutes continuent', type(error).__name__)
