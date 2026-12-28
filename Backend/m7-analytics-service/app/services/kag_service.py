"""Recherche guidée par les entités puis parcours du graphe, sans entraînement."""
import re
import unicodedata
from collections import defaultdict

from sqlalchemy import select

from app.entities.models import AuditEvent
from app.services.event_service import event_dict
from app.services.graph_service import GraphService


def normalize(value):
    return ''.join(c for c in unicodedata.normalize('NFKD', str(value).lower()) if not unicodedata.combining(c))


class KagService:
    def __init__(self, db):
        self.db = db

    def retrieve(self, question, owner, limit=50):
        # Le filtrage propriétaire précède toute recherche ou transmission au LLM.
        query = select(AuditEvent)
        if owner is not None:
            query = query.where(AuditEvent.owner_id == owner)
        records = list(self.db.scalars(query.order_by(AuditEvent.occurred_at.desc(), AuditEvent.id).limit(2000)))
        events = {event.id: event for event in records}
        graph = GraphService(self.db).read(owner)
        nodes = {node['id']: node for node in graph['nodes']}
        # Les nœuds Microservice ne sont pas des raccourcis reliant toutes les données.
        edges = [edge for edge in graph['edges'] if edge['evidenceId'] in events
                 and nodes.get(edge['source'], {}).get('data', {}).get('kind') != 'Microservice']
        adjacency = defaultdict(list)
        for edge in edges:
            adjacency[edge['source']].append(edge)
            adjacency[edge['target']].append(edge)
        text = normalize(question)
        aliases = {'Mission': r'mission', 'Exécution': r'execution', 'Agent': r'agent',
                   'Version d’agent': r'version(?:\s+d.agent)?', 'Benchmark': r'benchmark', 'Manche': r'(?:manche|run)'}
        requested = []
        for kind, pattern in aliases.items():
            for match in re.finditer(r'\b' + pattern + r'\s*(?:n[°o]?\s*)?[#:]?\s*(\d+)\b', text):
                requested.append((kind, match.group(1)))
        seeds = []
        for identifier, node in nodes.items():
            data = node['data']
            if any(data['kind'] == kind and re.search(r'\b' + re.escape(number) + r'\b', data['label']) for kind, number in requested):
                seeds.append(identifier)
        safety_failures = ('securite' in text or 'safety' in text) and any(word in text for word in ('echou', 'fail', 'rejete'))
        failed = {event.id for event in records if 'SAFETY' in event.type.upper()
                  and str(event.payload.get('verdict', '')).upper() in ('FAIL', 'FAILED', 'BLOCK', 'BLOCKED', 'REJECTED')}
        if safety_failures:
            seeds = list({endpoint for edge in edges if edge['evidenceId'] in failed
                          for endpoint in (edge['source'], edge['target'])
                          if nodes[endpoint]['data']['kind'] in ('Agent', 'Version d’agent')})
        selected = set(failed) if safety_failures else set()
        frontier = set(seeds)
        visited = set(seeds)
        paths = []
        # Quatre arêtes permettent événement -> agent/version -> événement -> mission.
        for hop in range(4):
            next_frontier = set()
            for identifier in sorted(frontier):
                for edge in adjacency[identifier]:
                    selected.add(edge['evidenceId'])
                    paths.append({'source': nodes[edge['source']]['data']['label'],
                                  'relation': edge['label'], 'target': nodes[edge['target']]['data']['label'],
                                  'eventId': edge['evidenceId'], 'hop': hop + 1})
                    neighbor = edge['target'] if edge['source'] == identifier else edge['source']
                    if neighbor not in visited:
                        next_frontier.add(neighbor)
            visited.update(next_frontier)
            frontier = next_frontier
            if not frontier or len(selected) >= limit:
                break
        strategy = 'security_failure_graph' if safety_failures else 'entity_graph_traversal' if requested else 'recent_authorized_graph'
        # Une entité inexistante ne doit pas être remplacée par des données d'un autre agent.
        if not requested and not safety_failures:
            selected = set(list(events)[:limit])
        result = [event_dict(event) for identifier, event in events.items() if identifier in selected][:limit]
        allowed = {event['id'] for event in result}
        unique_paths = {tuple(path.values()): path for path in paths if path['eventId'] in allowed}
        if not paths:
            unique_paths = {edge['id']: {'source': nodes[edge['source']]['data']['label'], 'relation': edge['label'],
                                       'target': nodes[edge['target']]['data']['label'], 'eventId': edge['evidenceId'], 'hop': 1}
                            for edge in edges if edge['evidenceId'] in allowed}
        return {'events': result, 'paths': list(unique_paths.values())[:150],
                'retrieval': {'method': 'KAG', 'strategy': strategy,
                              'entities': [f'{kind} {number}' for kind, number in requested],
                              'eventCount': len(result), 'candidateCount': len(records),
                              'boundedToLatest': 2000, 'maxHops': 4}}
