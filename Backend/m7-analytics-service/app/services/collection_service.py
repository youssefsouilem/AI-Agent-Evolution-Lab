"""Collecte REST en lecture seule. Un instantané n'est jamais présenté comme un événement historique émis."""
import asyncio
import hashlib
import json
import time
from datetime import datetime, timezone

import httpx
from sqlalchemy import select

from app.dto.schemas import EventMessage
from app.entities.models import SourceConfig
from app.services.event_service import EventService

TYPES = {'M1': ['AGENT_SNAPSHOT', 'AGENT_VERSION_SNAPSHOT'], 'M2': ['TOOL_SNAPSHOT'],
         'M3': ['MISSION_SNAPSHOT', 'EXECUTION_SNAPSHOT', 'EXECUTION_AGENT_SNAPSHOT'],
         'M4': ['BENCHMARK_SNAPSHOT'], 'M5': ['OPTIMIZATION_SNAPSHOT'], 'M6': ['MONITORING_SNAPSHOT']}


class CollectionService:
    def __init__(self, settings, sessions):
        self.settings, self.sessions = settings, sessions
        self.lock = asyncio.Lock()
        self.results = {}
        self.token, self.expires = None, 0

    def ensure_sources(self):
        with self.sessions() as db:
            for name, kinds in TYPES.items():
                source = db.scalar(select(SourceConfig).where(SourceConfig.service == name))
                if source is None:
                    db.add(SourceConfig(service=name, endpoint='/api/events', event_types=kinds, enabled=True))
                else:
                    source.event_types = sorted(set(source.event_types) | set(kinds))
            db.commit()

    async def headers(self, client):
        if not self.settings.service_client_id or not self.settings.service_client_secret.get_secret_value():
            raise ValueError('Client technique de collecte non configuré')
        if not self.token or time.monotonic() >= self.expires:
            response = await client.post(self.settings.keycloak_issuer + '/protocol/openid-connect/token', data={
                'grant_type': 'client_credentials', 'client_id': self.settings.service_client_id,
                'client_secret': self.settings.service_client_secret.get_secret_value()})
            response.raise_for_status()
            value = response.json()
            self.token = value['access_token']
            self.expires = time.monotonic() + max(0, int(value['expires_in']) - 30)
        return {'Authorization': 'Bearer ' + self.token}

    @staticmethod
    def items(value):
        if isinstance(value, list):
            return value
        if isinstance(value, dict) and isinstance(value.get('content'), list):
            return value['content']
        if isinstance(value, dict) and isinstance(value.get('items'), list):
            return value['items']
        raise ValueError('Contrat de liste incompatible')

    def store(self, service, kind, payload, owner=None):
        # Liste blanche : aucun prompt système, clé API ou jeton n'est collecté.
        fingerprint = hashlib.sha256(json.dumps([service, kind, owner, payload], sort_keys=True, ensure_ascii=False).encode()).hexdigest()
        message = EventMessage(eventId=f'snapshot:{service}:{fingerprint}', source=service, type=kind,
                               ownerId=str(owner) if owner else None, payload={**payload, 'collectionMode': 'REST_SNAPSHOT'},
                               correlationId=f"mission:{payload['missionId']}" if payload.get('missionId') else None)
        with self.sessions() as db:
            _, created = EventService(db).ingest(message)
            db.commit()
        return int(created)

    async def collect(self):
        if self.lock.locked():
            return {'running': True, 'services': self.results}
        async with self.lock:
            self.ensure_sources()
            async with httpx.AsyncClient(timeout=8, follow_redirects=False, trust_env=False) as client:
                try:
                    headers = await self.headers(client)
                except Exception:
                    self.results = {name: {'status': 'AUTHENTICATION_REQUIRED', 'imported': 0} for name in TYPES}
                    return {'running': False, 'services': self.results}
                for name in TYPES:
                    result = {'status': 'UP', 'imported': 0, 'observed': 0, 'checkedAt': datetime.now(timezone.utc).isoformat()}
                    base = self.settings.upstream_urls.get(name, '').rstrip('/')
                    if not base:
                        self.results[name] = {**result, 'status': 'NOT_CONFIGURED'}
                        continue
                    with self.sessions() as db:
                        enabled = db.scalar(select(SourceConfig).where(SourceConfig.service == name, SourceConfig.enabled.is_(True)))
                    if not enabled:
                        self.results[name] = {**result, 'status': 'DISABLED'}
                        continue
                    async def get(path):
                        response = await client.get(base + path, headers=headers)
                        response.raise_for_status()
                        return self.items(response.json())
                    try:
                        if name == 'M1':
                            for agent in (await get('/api/agents?all=true'))[:100]:
                                owner = agent.get('ownerId')
                                result['imported'] += self.store(name, 'AGENT_SNAPSHOT', {'agentId': agent['id'], 'name': str(agent.get('name', ''))[:300], 'status': agent.get('status')}, owner)
                                result['observed'] += 1
                                for version in (await get(f"/api/agents/{agent['id']}/versions"))[:30]:
                                    result['imported'] += self.store(name, 'AGENT_VERSION_SNAPSHOT', {'agentId': agent['id'], 'agentVersionId': version['id'], 'model': version.get('model'), 'active': version.get('active')}, owner)
                        elif name == 'M3':
                            for mission in (await get('/api/missions?page=0&size=100'))[:100]:
                                owner = mission.get('ownerId')
                                mid = mission['id']
                                result['imported'] += self.store(name, 'MISSION_SNAPSHOT', {'missionId': mid, 'name': str(mission.get('name', ''))[:300], 'status': mission.get('status')}, owner)
                                result['observed'] += 1
                                for execution in (await get(f'/api/missions/{mid}/executions'))[:30]:
                                    eid = execution['id']
                                    payload = {key: execution.get(key) for key in ['status', 'metricsSource', 'totalTokensUsed', 'totalDurationMs', 'publicationStatus']}
                                    payload.update(missionId=mid, executionId=eid)
                                    result['imported'] += self.store(name, 'EXECUTION_SNAPSHOT', payload, owner)
                                    for run in (await get(f'/api/executions/{eid}/steps'))[:100]:
                                        # Les IDs d'agents viennent des étapes enregistrées, pas du LLM.
                                        details = await client.get(base + f'/api/missions/{mid}/workflow', headers=headers)
                                        details.raise_for_status()
                                        workflow = details.json()
                                        steps = workflow.get('steps', []) if isinstance(workflow, dict) else []
                                        step = next((step for step in steps if step.get('id') == run.get('missionStepId')), {})
                                        if step.get('agentId'):
                                            result['imported'] += self.store(name, 'EXECUTION_AGENT_SNAPSHOT', {'missionId': mid, 'executionId': eid, 'agentId': step['agentId'], 'agentVersionId': step.get('agentVersionId'), 'status': run.get('status'), 'tokensUsed': run.get('tokensUsed')}, owner)
                        else:
                            path, kind, fields = {
                                'M2': ('/api/tools', 'TOOL_SNAPSHOT', ['name', 'status']),
                                'M4': ('/api/benchmarks', 'BENCHMARK_SNAPSHOT', ['name', 'status', 'kind']),
                                'M5': ('/api/optimizations', 'OPTIMIZATION_SNAPSHOT', ['name', 'status', 'agentVersionId']),
                                'M6': ('/api/anomaly-checks', 'MONITORING_SNAPSHOT', ['executionId', 'agentId', 'agentVersionId', 'severity', 'blocking', 'anomalyDetected', 'reason', 'source']),
                            }[name]
                            for row in (await get(path))[:100]:
                                payload = {field: row.get(field) for field in fields}
                                payload['sourceRecordId'] = row.get('id')
                                if name == 'M4': payload['benchmarkId'] = row.get('id')
                                result['imported'] += self.store(name, kind, payload, row.get('ownerId'))
                                result['observed'] += 1
                    except httpx.HTTPStatusError as error:
                        result['status'] = f'HTTP_{error.response.status_code}'
                    except httpx.RequestError:
                        result['status'] = 'UNAVAILABLE'
                    except Exception:
                        result['status'] = 'INCOMPATIBLE_OR_PARTIAL'
                    self.results[name] = result
            return {'running': False, 'services': self.results}

    async def run(self):
        while True:
            try:
                await self.collect()
            except Exception:
                # Aucun contenu de réponse externe ou secret dans les logs.
                self.results['collector'] = {'status': 'FAILED'}
            await asyncio.sleep(max(30, self.settings.collection_interval_seconds))
