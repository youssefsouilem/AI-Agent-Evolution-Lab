import hashlib
import json

from pydantic import ValidationError

from app.dto.schemas import AnomalyDetectedPayload, BattlePayload, SafetyPayload
from app.entities.models import AuditEvent, BattleResult, SafetyResult, SourceConfig, now
from app.exceptions.handlers import AppError
from app.services.graph_service import GraphService

KNOWN_EVENTS = {
    'AGENT_CREATED', 'AGENT_VERSION_CREATED', 'AGENT_EXECUTED',
    'TOOL_ACCESS_GRANTED', 'TOOL_ACCESS_DENIED', 'MISSION_CREATED', 'MISSION_STARTED',
    'MISSION_COMPLETED', 'MISSION_FAILED', 'BATTLE_EVALUATED', 'SAFETY_TEST_COMPLETED',
    'OPTIMIZATION_COMPLETED', 'MONITORING_RECORDED', 'ANOMALY_DETECTED',
}


def event_dict(event):
    payload = event.payload
    return {
        'id': event.id, 'source': event.source, 'type': event.type,
        'ownerId': event.owner_id, 'correlationId': event.correlation_id,
        'occurredAt': event.occurred_at.isoformat() + ('Z' if event.occurred_at.tzinfo is None else ''),
        'receivedAt': event.received_at.isoformat(), 'annotation': event.annotation,
        'agentVersionId': payload.get('agentVersionId'), 'executionId': payload.get('executionId'),
        'score': payload.get('score'), 'verdict': payload.get('verdict'), 'status': payload.get('status'),
        'payload': payload,
    }


class EventService:
    def __init__(self, db):
        self.db = db

    def ingest(self, message):
        registered = self.db.find(SourceConfig, {'service': message.source})
        configured_types = {name for source in registered if source.enabled for name in source.event_types}
        if not registered or message.type not in configured_types:
            raise AppError(422, 'Source non autorisée', 'Déclarez une source active acceptant ce type d’événement dans M7.')
        if message.type not in KNOWN_EVENTS | configured_types:
            raise AppError(422, 'Événement inconnu', 'Ce type d’événement n’est pas accepté par M7.')
        payload = message.payload
        try:
            if message.type == 'BATTLE_EVALUATED':
                payload = BattlePayload.model_validate(payload).model_dump()
            elif message.type == 'SAFETY_TEST_COMPLETED':
                payload = SafetyPayload.model_validate(payload).model_dump()
            elif message.type == 'ANOMALY_DETECTED':
                payload = AnomalyDetectedPayload.model_validate(payload).model_dump(mode='json')
        except ValidationError:
            raise AppError(422, 'Résultat invalide', 'Le contenu du résultat ne respecte pas le contrat de cet événement.') from None
        if message.type not in {'BATTLE_EVALUATED', 'SAFETY_TEST_COMPLETED'} and not message.eventId:
            raise AppError(422, 'Identifiant manquant', 'Un événement transverse doit fournir eventId.')
        fingerprint = hashlib.sha256(json.dumps(message.model_dump(mode='json'), sort_keys=True).encode()).hexdigest()
        identifier = message.eventId or (f"battle:{payload['runId']}" if message.type == 'BATTLE_EVALUATED' else f'safety:{fingerprint}')
        existing = self.db.get(AuditEvent, identifier)
        if existing:
            if (existing.payload != payload or existing.type != message.type or existing.source != message.source
                    or existing.owner_id != message.ownerId or existing.correlation_id != message.correlationId):
                raise AppError(409, 'Identifiant réutilisé', 'Cet identifiant est déjà associé à un autre événement.')
            # MongoDB writes are immediate: a retry also repairs an interrupted graph projection.
            GraphService(self.db).project(existing)
            self.db.flush()
            return existing, False
        if message.type == 'BATTLE_EVALUATED':
            prior = self.db.first(BattleResult, {'run_id': payload['runId']})
            if prior:
                event = self.db.get(AuditEvent, prior.event_id)
                if event.payload != payload or event.owner_id != message.ownerId or event.correlation_id != message.correlationId:
                    raise AppError(409, 'Manche déjà enregistrée', 'Ce runId contient déjà un résultat différent.')
                return event, False
        event = AuditEvent(id=identifier, source=message.source, type=message.type, payload=payload,
                           owner_id=message.ownerId, correlation_id=message.correlationId,
                           occurred_at=message.occurredAt or now())
        self.db.add(event)
        self.db.flush()
        if message.type == 'BATTLE_EVALUATED':
            self.db.add(BattleResult(run_id=payload['runId'], event_id=identifier,
                                    agent_version_id=payload['agentVersionId'], benchmark_id=payload['benchmarkId'],
                                    score=payload['score'], status=payload['status']))
        elif message.type == 'SAFETY_TEST_COMPLETED':
            self.db.add(SafetyResult(event_id=identifier, agent_version_id=payload['agentVersionId'],
                                    test_type=payload['type'], verdict=payload['verdict']))
        GraphService(self.db).project(event)
        self.db.flush()
        return event, True