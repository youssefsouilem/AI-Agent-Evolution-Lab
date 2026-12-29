from uuid import uuid4

from fastapi.testclient import TestClient

from app.config.settings import Settings
from app.main import create_app


def test_nonlocal_client_cannot_choose_role():
    app = create_app(Settings(mongodb_uri=f'mongomock://{uuid4()}', auth_mode='dev', _env_file=None))
    with TestClient(app, client=('192.0.2.20', 10000)) as client:
        assert client.get('/api/audit', headers={'X-Dev-User': 'admin', 'X-Dev-Role': 'ADMIN'}).status_code == 403


def test_payload_cannot_choose_owner_for_report(client, admin):
    response = client.post('/api/reports', headers=admin, json={
        'title': 'Test', 'question': 'Test', 'answer': 'Test', 'evidence': [], 'ownerId': 'bob'})
    assert response.status_code == 422
