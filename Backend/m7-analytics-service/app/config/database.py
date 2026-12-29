"""Acces MongoDB de M7.

Une "session" garde la meme facon de travailler qu'avant (get, add, flush, commit, delete) :
les services restent lisibles, seule la base change (MySQL -> MongoDB).
MongoDB (installation simple) n'a pas de transaction multi-documents : chaque ecriture est immediate,
et l'ingestion est idempotente (meme identifiant = meme evenement, jamais de doublon).
"""
import threading
from datetime import datetime, timezone

from pymongo import ASCENDING, MongoClient
from pymongo.errors import DuplicateKeyError

_mock_clients: dict = {}
_lock = threading.Lock()

IntegrityError = DuplicateKeyError  # meme role que l'ancienne erreur SQL : identifiant ou configuration deja presents


def _client(uri: str):
    if uri.startswith('mongomock'):  # tests : fausse base en memoire, partagee par adresse (survit a un redemarrage de l'app)
        import mongomock
        with _lock:
            return _mock_clients.setdefault(uri, mongomock.MongoClient())
    return MongoClient(uri, serverSelectionTimeoutMS=5000)


def naive_utc(value):
    """Toutes les dates sont gardees en UTC sans fuseau (comme MongoDB les relit) : pas de melange possible."""
    if isinstance(value, datetime) and value.tzinfo is not None:
        return value.astimezone(timezone.utc).replace(tzinfo=None)
    return value


class MongoSession:
    """Petite unite de travail : suit les objets lus/ajoutes et ecrit les changements au flush/commit."""

    def __init__(self, database):
        self.database = database
        self._known = {}      # (Modele, id) -> (objet, copie du document au dernier enregistrement)
        self._new = []
        self._deleted = []

    # --- cycle de vie ---
    def __enter__(self):
        return self

    def __exit__(self, *_):
        self.close()

    def close(self):
        self._known, self._new, self._deleted = {}, [], []

    def commit(self):
        self.flush()

    def rollback(self):
        self._new, self._deleted = [], []

    def flush(self):
        for item in self._new:
            doc = item.to_doc()
            self.database[item.collection].insert_one(doc)
            self._known[(type(item), item.id)] = (item, item.to_doc())
        self._new = []
        for key, (item, snapshot) in list(self._known.items()):
            if item in self._deleted:
                continue
            doc = item.to_doc()
            if doc != snapshot:
                self.database[item.collection].replace_one({'_id': item.id}, doc)
                self._known[key] = (item, doc)
        for item in self._deleted:
            self.database[item.collection].delete_one({'_id': item.id})
            self._known.pop((type(item), item.id), None)
        self._deleted = []

    # --- ecriture ---
    def add(self, item):
        item.prepare()
        if item not in self._new and (type(item), item.id) not in self._known:
            self._new.append(item)

    def delete(self, item):
        if item in self._new:
            self._new.remove(item)
        else:
            self._deleted.append(item)

    def delete_many(self, model, flt):
        self.flush()
        col = self.database[model.collection]
        flt = _translate(flt)
        ids = [doc['_id'] for doc in col.find(flt, {'_id': 1})]
        if ids:
            col.delete_many({'_id': {'$in': ids}})
        for identifier in ids:
            self._known.pop((model, identifier), None)
        return len(ids)

    # --- lecture ---
    def _wrap(self, model, doc):
        key = (model, doc['_id'])
        if key in self._known:
            return self._known[key][0]
        item = model.from_doc(doc)
        self._known[key] = (item, item.to_doc())
        return item

    def get(self, model, identifier):
        self.flush()
        doc = self.database[model.collection].find_one({'_id': identifier})
        return None if doc is None else self._wrap(model, doc)

    def find(self, model, flt=None, sort=None, limit=0, skip=0):
        self.flush()
        cursor = self.database[model.collection].find(_translate(flt or {}))
        if sort:
            cursor = cursor.sort(sort)
        if skip:
            cursor = cursor.skip(skip)
        if limit:
            cursor = cursor.limit(limit)
        return [self._wrap(model, doc) for doc in cursor]

    def first(self, model, flt=None, sort=None):
        found = self.find(model, flt, sort, limit=1)
        return found[0] if found else None

    def exists(self, model, flt=None):
        self.flush()
        return self.database[model.collection].count_documents(_translate(flt or {}), limit=1) > 0

    def ids(self, model, flt=None):
        self.flush()
        return [doc['_id'] for doc in self.database[model.collection].find(_translate(flt or {}), {'_id': 1})]

    def distinct(self, model, field, flt=None):
        self.flush()
        return self.database[model.collection].distinct(field, _translate(flt or {}))


def _translate(flt):
    """'id' (nom Python) devient '_id' (nom MongoDB)."""
    return {('_id' if key == 'id' else key): value for key, value in flt.items()}


INDEXES = {
    'audit_event': [('occurred_at',), ('owner_id',), ('correlation_id',), ('type',)],
    'battle_result': [('agent_version_id',)],
    'knowledge_node': [('owner_id',), ('evidence_id',)],
    'knowledge_edge': [('evidence_id',), ('provenance',)],
    'analysis_report': [('owner_id',)],
}
UNIQUE = {
    'battle_result': [('run_id',), ('event_id',)],
    'safety_result': [('event_id',)],
    'source_config': [('service', 'endpoint')],
}


def create_database(uri: str, name: str = 'm7_event_logging'):
    """Retourne (client, fabrique de sessions). Rien ne se connecte avant la premiere vraie requete."""
    client = _client(uri)
    database = client[name]
    return client, (lambda: MongoSession(database))


def ensure_indexes(sessions):
    database = sessions().database
    for collection, keys in INDEXES.items():
        for key in keys:
            database[collection].create_index([(field, ASCENDING) for field in key])
    for collection, keys in UNIQUE.items():
        for key in keys:
            database[collection].create_index([(field, ASCENDING) for field in key], unique=True)
