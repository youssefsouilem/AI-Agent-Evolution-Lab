import httpx
from pydantic import SecretStr


def test_rest_collection_is_idempotent_and_excludes_secrets(client, admin, monkeypatch):
    settings = client.app.state.settings
    settings.service_client_id = 'test-collector'
    settings.service_client_secret = SecretStr('test-secret')
    settings.upstream_urls = {'M1': 'http://m1', 'M3': 'http://m3', 'M2': 'http://offline'}
    original = httpx.AsyncClient
    def remote(request):
        if request.url.path.endswith('/token'):
            return httpx.Response(200, json={'access_token': 'test-token', 'expires_in': 300})
        assert request.headers.get('Authorization') == 'Bearer test-token'
        if request.url.host == 'offline':
            raise httpx.ConnectError('offline')
        if request.url.host == 'm1':
            if request.url.path.endswith('/versions'):
                return httpx.Response(200, json=[{'id': 317, 'model': 'test', 'active': True, 'apiKey': 'DO-NOT-COLLECT'}])
            return httpx.Response(200, json=[{'id': 87, 'ownerId': 'alice', 'name': 'Analyse', 'status': 'ACTIVE', 'systemPrompt': 'DO-NOT-COLLECT'}])
        if request.url.path == '/api/missions':
            return httpx.Response(200, json={'content': [{'id': 77, 'ownerId': 'alice', 'name': 'Mission'}]})
        return httpx.Response(200, json=[])
    monkeypatch.setattr('app.services.collection_service.httpx.AsyncClient', lambda **kwargs: original(transport=httpx.MockTransport(remote), **kwargs))
    assert client.post('/api/collection/sync', headers={'X-Dev-User': 'alice'}).status_code == 403
    first = client.post('/api/collection/sync', headers=admin)
    assert first.status_code == 200
    assert first.json()['services']['M1']['imported'] == 2
    assert first.json()['services']['M2']['status'] == 'UNAVAILABLE'
    second = client.post('/api/collection/sync', headers=admin)
    assert second.json()['services']['M1']['imported'] == 0
    history = client.get('/api/history', headers={'X-Dev-User': 'alice'}).json()
    assert len(history) == 3
    assert 'DO-NOT-COLLECT' not in str(history)
    assert all(event['payload']['collectionMode'] == 'REST_SNAPSHOT' for event in history)
    assert client.get('/api/history', headers={'X-Dev-User': 'bob'}).json() == []
