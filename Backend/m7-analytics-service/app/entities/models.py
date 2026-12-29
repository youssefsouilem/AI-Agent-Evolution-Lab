"""Documents MongoDB de M7. Memes noms de champs que les anciennes tables MySQL (une collection par ancienne table)."""
from datetime import datetime, timezone
from uuid import uuid4

from app.config.database import naive_utc


def now():
    return datetime.now(timezone.utc)


def identifier():
    return str(uuid4())


class Document:
    collection = ''
    fields = ()          # champs enregistres
    defaults = {}        # champ -> valeur ou fonction fabriquant la valeur
    id_from = None       # si renseigne, l'identifiant est copie depuis ce champ (ex. event_id)

    def __init__(self, **values):
        for name in ('id',) + tuple(self.fields):
            if name in values:
                value = values.pop(name)
            elif name in self.defaults:
                default = self.defaults[name]
                value = default() if callable(default) else default
            else:
                value = None
            setattr(self, name, value)
        if values:
            raise TypeError(f'Champ inconnu : {", ".join(values)}')

    def __setattr__(self, name, value):
        super().__setattr__(name, naive_utc(value))

    def prepare(self):
        if self.id is None:
            self.id = getattr(self, self.id_from) if self.id_from else identifier()

    def to_doc(self):
        doc = {name: getattr(self, name) for name in self.fields}
        doc['_id'] = self.id
        return doc

    @classmethod
    def from_doc(cls, doc):
        values = {name: doc.get(name) for name in cls.fields}
        return cls(id=doc['_id'], **values)


class AuditEvent(Document):
    collection = 'audit_event'
    fields = ('source', 'type', 'owner_id', 'correlation_id', 'occurred_at', 'received_at', 'payload', 'annotation')
    defaults = {'received_at': now, 'annotation': ''}


class BattleResult(Document):
    collection = 'battle_result'
    fields = ('run_id', 'event_id', 'agent_version_id', 'benchmark_id', 'status', 'score')
    id_from = 'event_id'


class SafetyResult(Document):
    collection = 'safety_result'
    fields = ('event_id', 'agent_version_id', 'test_type', 'verdict')
    id_from = 'event_id'


class SourceConfig(Document):
    collection = 'source_config'
    fields = ('service', 'endpoint', 'event_types', 'enabled')
    defaults = {'enabled': True}


class KnowledgeNode(Document):
    collection = 'knowledge_node'
    fields = ('label', 'kind', 'source', 'owner_id', 'evidence_id')


class KnowledgeEdge(Document):
    collection = 'knowledge_edge'
    fields = ('source', 'target', 'label', 'evidence_id', 'provenance')
    defaults = {'provenance': 'event'}


class Report(Document):
    collection = 'analysis_report'
    fields = ('owner_id', 'title', 'question', 'answer', 'evidence', 'created_at')
    defaults = {'created_at': now}
