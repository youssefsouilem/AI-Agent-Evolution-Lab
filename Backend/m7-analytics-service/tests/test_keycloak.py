from uuid import uuid4

from datetime import datetime, timedelta, timezone

import jwt
import pytest
from cryptography.hazmat.primitives.asymmetric import rsa
from fastapi.testclient import TestClient

from app.config.settings import Settings
from app.main import create_app


@pytest.fixture
def secured(monkeypatch):
    key = rsa.generate_private_key(public_exponent=65537, key_size=2048)
    class Keys:
        def get_signing_key_from_jwt(self, token):
            class SigningKey:
                pass
            result = SigningKey()
            result.key = key.public_key()
            return result
    monkeypatch.setattr('app.config.security.key_client', lambda issuer: Keys())
    settings = Settings(mongodb_uri=f'mongomock://{uuid4()}', auth_mode='keycloak', _env_file=None)
    app = create_app(settings)
    def token(role='user', **changes):
        now = datetime.now(timezone.utc)
        payload = {'sub': 'alice', 'iss': settings.keycloak_issuer, 'aud': settings.keycloak_audience,
                   'iat': now, 'exp': now + timedelta(minutes=5), 'typ': 'Bearer', 'realm_access': {'roles': [role]}}
        payload.update(changes)
        return {'Authorization': 'Bearer ' + jwt.encode(payload, key, algorithm='RS256')}
    with TestClient(app) as client:
        yield client, token


def test_jwt_and_roles_and_development_headers_cannot_override_identity(secured):
    client, token = secured
    assert client.get('/api/history', headers={'X-Dev-User': 'root', 'X-Dev-Role': 'ADMIN'}).status_code == 401
    assert client.get('/api/history', headers=token()).status_code == 200
    assert client.get('/api/audit', headers={**token(), 'X-Dev-Role': 'ADMIN'}).status_code == 403
    assert client.get('/api/audit', headers=token('admin')).status_code == 200
    assert client.get('/api/collection/status', headers=token()).status_code == 403
    assert client.get('/api/collection/status', headers=token('admin')).status_code == 200


@pytest.mark.parametrize('changes', [
    {'aud': 'another-service'}, {'iss': 'http://other/realm'},
    {'exp': datetime.now(timezone.utc) - timedelta(minutes=1)}, {'typ': 'ID'},
])
def test_invalid_claims_rejected(secured, changes):
    client, token = secured
    assert client.get('/api/history', headers=token(**changes)).status_code == 401


def test_modified_signature_rejected(secured):
    client, token = secured
    header = token()['Authorization']
    parts = header.split('.')
    parts[2] = ('A' if parts[2][0] != 'A' else 'B') + parts[2][1:]
    assert client.get('/api/history', headers={'Authorization': '.'.join(parts)}).status_code == 401
