from statistics import mean

from sqlalchemy import delete, select

from app.entities.models import AuditEvent, BattleResult, KnowledgeEdge, KnowledgeNode, Report, SafetyResult, SourceConfig, identifier, now
from app.exceptions.handlers import AppError
from app.repositories.analytics_repository import AnalyticsRepository
from app.services.event_service import event_dict


def source_dict(item):
    return {'id': item.id, 'service': item.service, 'endpoint': item.endpoint,
            'eventTypes': item.event_types, 'enabled': item.enabled}


def report_dict(item):
    return {'id': item.id, 'title': item.title, 'question': item.question, 'answer': item.answer,
            'evidence': item.evidence, 'createdAt': item.created_at.isoformat()}


class AnalyticsService:
    def __init__(self, db):
        self.db = db
        self.repo = AnalyticsRepository(db)

    def history(self, owner, version=None, event_type=None, limit=500, offset=0):
        return [event_dict(event) for event in self.repo.events(owner, version, event_type, limit, offset)]

    def compare(self, a, b, owner):
        def summarize(version):
            scores = [battle.score for battle, event in self.repo.scores(version, owner)]
            return {'agentVersionId': version, 'count': len(scores), 'averageScore': mean(scores) if scores else None}
        return {'a': summarize(a), 'b': summarize(b)}

    def alerts(self, owner):
        query = select(BattleResult.agent_version_id).join(AuditEvent, AuditEvent.id == BattleResult.event_id)
        if owner is not None:
            query = query.where(AuditEvent.owner_id == owner)
        versions = self.db.scalars(query.distinct()).all()
        alerts = []
        for version in versions:
            results = self.repo.scores(version, owner)[:6]
            if len(results) < 6:
                continue
            latest, event = results[0]
            average = mean(result.score for result, _ in results[1:6])
            drop = average - latest.score
            if drop > 10:
                alerts.append({'agentVersionId': version, 'eventId': event.id, 'runId': latest.run_id,
                               'latestScore': latest.score, 'previousFiveAverage': average, 'drop': drop})
        return alerts

    def audit_action(self, user, action, payload):
        self.db.add(AuditEvent(id=identifier(), source='M7', type=action, owner_id=user.subject,
                               occurred_at=now(), payload=payload))

    def annotate(self, identifier, data, user):
        item = self.repo.get(AuditEvent, identifier)
        item.annotation = data.annotation
        self.audit_action(user, 'ANNOTATION_UPDATED', {'eventId': identifier})

    def save_source(self, data, user, identifier=None):
        item = self.repo.get(SourceConfig, identifier) if identifier else SourceConfig()
        item.service, item.endpoint = data.service, data.endpoint
        item.event_types, item.enabled = data.eventTypes, data.enabled
        self.db.add(item)
        self.db.flush()
        self.audit_action(user, 'SOURCE_UPDATED' if identifier else 'SOURCE_CREATED', {'sourceId': item.id})
        return source_dict(item)

    def save_report(self, data, user):
        for proof in data.evidence:
            event = self.repo.get(AuditEvent, proof.eventId)
            if not user.admin and event.owner_id != user.subject:
                raise AppError(403, 'Preuve inaccessible', 'Le rapport référence un événement non autorisé.')
        item = Report(owner_id=user.subject, title=data.title, question=data.question,
                      answer=data.answer, evidence=[proof.model_dump() for proof in data.evidence])
        self.db.add(item)
        self.db.flush()
        return report_dict(item)

    def remove_history(self, identifiers, user, enabled):
        if not enabled:
            raise AppError(403, 'Conservation de l’audit', 'La suppression est désactivée par la politique de conservation de M7.')
        identifiers = set(identifiers)
        events = [self.repo.get(AuditEvent, value) for value in identifiers]
        if self.db.scalar(select(KnowledgeEdge.id).where(KnowledgeEdge.evidence_id.in_(identifiers), KnowledgeEdge.provenance == 'manual').limit(1)):
            raise AppError(409, 'Preuve encore utilisée', 'Supprimez les corrections manuelles liées avant cet événement.')
        for report in self.db.scalars(select(Report)):
            if any(proof.get('eventId') in identifiers for proof in report.evidence):
                raise AppError(409, 'Preuve conservée', 'Un rapport enregistré utilise un événement de la sélection.')
        # Conserver l'intégrité : retirer les liens, puis les nœuds, puis les événements.
        nodes = list(self.db.scalars(select(KnowledgeNode.id).where(KnowledgeNode.evidence_id.in_(identifiers))))
        if nodes and self.db.scalar(select(KnowledgeEdge.id).where(
                KnowledgeEdge.provenance == 'manual',
                KnowledgeEdge.source.in_(nodes) | KnowledgeEdge.target.in_(nodes)).limit(1)):
            raise AppError(409, 'Entité encore utilisée', 'Une relation manuelle utilise une entité concernée par cette suppression.')
        self.db.execute(delete(KnowledgeEdge).where(KnowledgeEdge.evidence_id.in_(identifiers)))
        if nodes:
            self.db.execute(delete(KnowledgeEdge).where(KnowledgeEdge.source.in_(nodes) | KnowledgeEdge.target.in_(nodes)))
            self.db.execute(delete(KnowledgeNode).where(KnowledgeNode.id.in_(nodes)))
        self.db.execute(delete(BattleResult).where(BattleResult.event_id.in_(identifiers)))
        self.db.execute(delete(SafetyResult).where(SafetyResult.event_id.in_(identifiers)))
        for event in events:
            self.db.delete(event)
        self.db.flush()
        from app.services.graph_service import GraphService
        GraphService(self.db).rebuild()
        self.audit_action(user, 'EVENTS_DELETED', {'eventIds': sorted(identifiers)})
