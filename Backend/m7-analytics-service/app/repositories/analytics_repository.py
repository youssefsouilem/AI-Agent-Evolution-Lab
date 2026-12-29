from app.entities.models import AuditEvent, BattleResult, KnowledgeEdge, KnowledgeNode, Report, SourceConfig
from app.exceptions.handlers import AppError

NEWEST_FIRST = [('occurred_at', -1), ('received_at', -1)]


class AnalyticsRepository:
    def __init__(self, session):
        self.db = session

    def get(self, model, identifier):
        item = self.db.get(model, identifier)
        if item is None:
            raise AppError(404, 'Élément introuvable', 'Aucun élément ne correspond à cet identifiant.')
        return item

    def events(self, owner=None, version=None, event_type=None, limit=500, offset=0):
        flt = {}
        if owner is not None:
            flt['owner_id'] = owner
        if version is not None:
            flt['id'] = {'$in': [battle.event_id for battle in self.db.find(BattleResult, {'agent_version_id': version})]}
        if event_type:
            flt['type'] = event_type
        return self.db.find(AuditEvent, flt, NEWEST_FIRST, limit, offset)

    def scores(self, version, owner=None):
        """Manches terminees avec score pour une version, de la plus recente a la plus ancienne : [(resultat, evenement)]."""
        battles = self.db.find(BattleResult, {'agent_version_id': version, 'status': 'COMPLETED', 'score': {'$ne': None}})
        flt = {'id': {'$in': [battle.event_id for battle in battles]}}
        if owner is not None:
            flt['owner_id'] = owner
        events = {event.id: event for event in self.db.find(AuditEvent, flt)}
        pairs = [(battle, events[battle.event_id]) for battle in battles if battle.event_id in events]
        pairs.sort(key=lambda pair: (pair[1].occurred_at, pair[1].received_at), reverse=True)
        return pairs

    def sources(self):
        return self.db.find(SourceConfig, sort=[('service', 1)])

    def reports(self, owner=None):
        return self.db.find(Report, {} if owner is None else {'owner_id': owner}, [('created_at', -1)], 500)

    def nodes(self, owner=None):
        return self.db.find(KnowledgeNode, {} if owner is None else {'owner_id': owner}, limit=2000)

    def edges(self):
        return self.db.find(KnowledgeEdge, limit=5000)
