import hashlib

from sqlalchemy import delete, select

from app.entities.models import AuditEvent, KnowledgeEdge, KnowledgeNode
from app.exceptions.handlers import AppError
from app.repositories.analytics_repository import AnalyticsRepository


class GraphService:
    def __init__(self, db):
        self.db = db
        self.repo = AnalyticsRepository(db)

    def project(self, event):
        # Les identifiants de propriétaire séparent les sous-graphes privés.
        tenant = hashlib.sha256((event.owner_id or 'unassigned').encode()).hexdigest()[:16]
        event_node = self._node(f'{tenant}:event:{hashlib.sha256(event.id.encode()).hexdigest()[:24]}',
                                event.type, 'Événement', event)
        source_node = self._node(f'{tenant}:service:{event.source}', event.source, 'Microservice', event)
        self._edge(source_node, event_node, 'a produit', event)
        dimensions = [('agentVersionId', 'Version d’agent'), ('agentId', 'Agent'), ('missionId', 'Mission'),
                      ('runId', 'Manche'), ('benchmarkId', 'Benchmark'), ('executionId', 'Exécution')]
        for field, kind in dimensions:
            value = event.payload.get(field)
            if value is not None:
                node_id = f'{tenant}:{field}:{value}'
                if len(node_id) > 128:
                    continue
                target = self._node(node_id, f'{kind} {value}', kind, event)
                self._edge(event_node, target, 'concerne', event)
        # Relations explicites issues d'une même preuve, utilisables pour le parcours KAG.
        for left, right, relation in [('missionId', 'executionId', 'a pour exécution'),
                                      ('executionId', 'agentVersionId', 'utilise la version'),
                                      ('agentId', 'agentVersionId', 'possède la version')]:
            if event.payload.get(left) is not None and event.payload.get(right) is not None:
                source, target = f'{tenant}:{left}:{event.payload[left]}', f'{tenant}:{right}:{event.payload[right]}'
                if len(source) <= 128 and len(target) <= 128:
                    self._edge(source, target, relation, event)
        if event.correlation_id:
            trace = hashlib.sha256(event.correlation_id.encode()).hexdigest()[:24]
            target = self._node(f'{tenant}:trace:{trace}', f'Parcours {event.correlation_id}', 'Corrélation', event)
            self._edge(event_node, target, 'appartient au parcours', event)

    def _node(self, identifier, label, kind, event):
        if not self.db.get(KnowledgeNode, identifier):
            self.db.add(KnowledgeNode(id=identifier, label=label, kind=kind, source=event.source,
                                     owner_id=event.owner_id, evidence_id=event.id))
            self.db.flush()
        return identifier

    def _edge(self, source, target, label, event):
        identifier = hashlib.sha256(f'{event.id}:{source}:{target}'.encode()).hexdigest()
        if not self.db.get(KnowledgeEdge, identifier):
            self.db.add(KnowledgeEdge(id=identifier, source=source, target=target, label=label,
                                     evidence_id=event.id, provenance='event'))

    def read(self, owner):
        nodes = self.repo.nodes(owner)
        allowed = {node.id for node in nodes}
        visible_events = None if owner is None else set(self.db.scalars(select(AuditEvent.id).where(AuditEvent.owner_id == owner)))
        edges = [edge for edge in self.repo.edges() if edge.source in allowed and edge.target in allowed
                 and (visible_events is None or edge.evidence_id in visible_events)]
        return {
            'nodes': [{'id': node.id, 'position': {'x': (index % 4) * 300, 'y': (index // 4) * 160},
                       'data': {'label': node.label, 'kind': node.kind, 'source': node.source,
                                'evidenceId': node.evidence_id}} for index, node in enumerate(nodes)],
            'edges': [{'id': edge.id, 'source': edge.source, 'target': edge.target, 'label': edge.label,
                       'evidenceId': edge.evidence_id, 'provenance': edge.provenance} for edge in edges],
        }

    def save(self, data, identifier=None):
        self.repo.get(KnowledgeNode, data.source)
        self.repo.get(KnowledgeNode, data.target)
        self.repo.get(AuditEvent, data.evidenceId)
        edge = self.repo.get(KnowledgeEdge, identifier) if identifier else KnowledgeEdge()
        if identifier and edge.provenance != 'manual':
            raise AppError(409, 'Relation issue d’un événement', 'Ajoutez une correction manuelle sans falsifier le lien d’origine.')
        edge.source, edge.target, edge.label = data.source, data.target, data.label
        edge.evidence_id, edge.provenance = data.evidenceId, 'manual'
        self.db.add(edge)
        self.db.flush()
        return edge.id

    def rebuild(self):
        self.db.execute(delete(KnowledgeEdge).where(KnowledgeEdge.provenance == 'event'))
        for event in self.db.scalars(select(AuditEvent).order_by(AuditEvent.received_at)):
            self.project(event)
        self.db.flush()
