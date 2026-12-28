from sqlalchemy import select

from app.entities.models import AuditEvent, BattleResult, KnowledgeEdge, KnowledgeNode, Report, SourceConfig
from app.exceptions.handlers import AppError


class AnalyticsRepository:
    def __init__(self, session):
        self.db = session

    def get(self, model, identifier):
        item = self.db.get(model, identifier)
        if item is None:
            raise AppError(404, 'Élément introuvable', 'Aucun élément ne correspond à cet identifiant.')
        return item

    def events(self, owner=None, version=None, event_type=None, limit=500, offset=0):
        query = select(AuditEvent)
        if owner is not None:
            query = query.where(AuditEvent.owner_id == owner)
        if version is not None:
            # Filtrage indépendant du format JSON de MySQL ou SQLite.
            query = query.where(AuditEvent.id.in_(select(BattleResult.event_id).where(BattleResult.agent_version_id == version)))
        if event_type:
            query = query.where(AuditEvent.type == event_type)
        return list(self.db.scalars(query.order_by(AuditEvent.occurred_at.desc(), AuditEvent.received_at.desc()).limit(limit).offset(offset)))

    def scores(self, version, owner=None):
        query = select(BattleResult, AuditEvent).join(AuditEvent, BattleResult.event_id == AuditEvent.id).where(
            BattleResult.agent_version_id == version, BattleResult.status == 'COMPLETED', BattleResult.score.is_not(None))
        if owner is not None:
            query = query.where(AuditEvent.owner_id == owner)
        return self.db.execute(query.order_by(AuditEvent.occurred_at.desc(), AuditEvent.received_at.desc())).all()

    def sources(self):
        return list(self.db.scalars(select(SourceConfig).order_by(SourceConfig.service)))

    def reports(self, owner=None):
        query = select(Report)
        if owner is not None:
            query = query.where(Report.owner_id == owner)
        return list(self.db.scalars(query.order_by(Report.created_at.desc()).limit(500)))

    def nodes(self, owner=None):
        query = select(KnowledgeNode)
        if owner is not None:
            query = query.where(KnowledgeNode.owner_id == owner)
        return list(self.db.scalars(query.limit(2000)))

    def edges(self):
        return list(self.db.scalars(select(KnowledgeEdge).limit(5000)))
