import httpx
import json
import pytest
from pydantic import SecretStr

from conftest import battle


@pytest.mark.parametrize('proof,expected', [('battle:1', 200), ('E1', 200), ('private-or-invented-event', 502)])
def test_llm_output_requires_authorized_evidence(client, admin, monkeypatch, proof, expected):
    client.post('/api/events', headers=admin, json=battle())
    client.app.state.settings.llm_model = 'test-model'
    client.app.state.settings.llm_api_key = SecretStr('unit-test-placeholder')
    original_client = httpx.AsyncClient

    def provider(request):
        return httpx.Response(200, json={'choices': [{'message': {'content':
            '{"answer":"Le score enregistré est 88.","evidence":[{"eventId":"' + proof + '","summary":"Évaluation"}]}'}}]})

    monkeypatch.setattr('app.services.analysis_service.httpx.AsyncClient',
                        lambda **kwargs: original_client(transport=httpx.MockTransport(provider), **kwargs))
    result = client.post('/api/analysis', headers={'X-Dev-User': 'alice'},
                         json={'question': 'Quel est mon score ?', 'scope': 'mine'})
    assert result.status_code == expected, result.text
    if expected == 200:
        assert result.json()['evidence'][0]['eventId'] == 'battle:1'


def test_missing_failed_safety_data_does_not_call_provider(client, admin, monkeypatch):
    client.post('/api/events', headers=admin, json=battle())
    def forbidden(*args, **kwargs):
        pytest.fail('Aucune donnée de sécurité : aucun appel fournisseur attendu')
    monkeypatch.setattr('app.services.analysis_service.httpx.AsyncClient', forbidden)
    result = client.post('/api/analysis', headers={'X-Dev-User': 'alice'},
                         json={'question': 'Quelles versions ont échoué aux tests de sécurité ?', 'scope': 'mine'})
    assert result.status_code == 409
    assert 'Cela ne signifie pas' in result.json()['detail']


def test_provider_context_is_bounded_and_proofs_remain_authorized(client, admin, monkeypatch):
    from app.entities.models import AuditEvent, now
    from app.services.graph_service import GraphService
    with client.app.state.sessions() as db:
        for index in range(60):
            event = AuditEvent(id=f'large-{index}', source='M3', owner_id='alice', type='SNAPSHOT',
                               occurred_at=now(), payload={'missionId': index, 'output': 'texte ' * 15000})
            db.add(event); db.flush(); GraphService(db).project(event)
        db.commit()
    client.app.state.settings.llm_model = 'test-model'
    client.app.state.settings.llm_api_key = SecretStr('unit-test-placeholder')
    original_client = httpx.AsyncClient
    def provider(request):
        body = json.loads(request.content)
        assert len(body['messages'][1]['content']) < 14000
        assert body['max_completion_tokens'] == 1500
        context = json.loads(body['messages'][1]['content'])['data']
        assert context['retrieval']['contextLimited']
        assert all(len(e['payload']['output']) < 400 for e in context['events'])
        return httpx.Response(200, json={'choices': [{'message': {'content':
            '{"answer":"Données partielles.","evidence":[{"eventId":"E1","summary":"Extrait disponible"}]}'}}]})
    monkeypatch.setattr('app.services.analysis_service.httpx.AsyncClient',
                        lambda **kwargs: original_client(transport=httpx.MockTransport(provider), **kwargs))
    result = client.post('/api/analysis', headers={'X-Dev-User': 'alice'},
                         json={'question': 'Compare les événements des services', 'scope': 'mine'})
    assert result.status_code == 200, result.text
