"""Durable audit subscription. Acknowledge only after MongoDB persistence."""
import json
import logging
import threading
from contextlib import suppress

import pika
from pydantic import ValidationError
from pymongo.errors import PyMongoError

from app.dto.schemas import EventMessage
from app.entities.models import SourceConfig
from app.exceptions.handlers import AppError
from app.services.event_service import EventService

logger = logging.getLogger(__name__)


def decode_event(body):
    value = json.loads(body)
    if not isinstance(value, dict):
        raise ValueError('Un événement doit être un objet JSON.')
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
        ]:
            channel.exchange_declare(exchange=exchange, exchange_type='topic', durable=True)
            channel.queue_declare(queue=queue, durable=True,
                                  arguments={'x-dead-letter-exchange': 'm7.dead'})
            channel.queue_bind(queue=queue, exchange=exchange, routing_key=key)
            channel.basic_consume(queue=queue, on_message_callback=self.receive, auto_ack=False)
        for queue in filter(None, (q.strip() for q in s.rabbitmq_queues.split(','))):
            channel.queue_declare(queue=queue, durable=True)
            channel.basic_consume(queue=queue, on_message_callback=self.receive, auto_ack=False)
        channel.basic_qos(prefetch_count=1)

    def receive(self, channel, method, properties, body):
        try:
            event = decode_event(body)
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
