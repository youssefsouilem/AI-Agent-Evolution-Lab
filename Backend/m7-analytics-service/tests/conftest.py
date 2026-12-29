from uuid import uuid4

import pytest
from fastapi.testclient import TestClient

from app.config.settings import Settings
from app.main import create_app


@pytest.fixture
def client():
    app = create_app(Settings(mongodb_uri=f'mongomock://{uuid4()}', auth_mode='dev',
                              eureka_enabled=False, _env_file=None))
    with TestClient(app) as client:
        yield client


@pytest.fixture
def admin():
    return {'X-Dev-User': 'admin', 'X-Dev-Role': 'ADMIN'}


def battle(run=1, version=3, score=88, owner='alice', date='2026-12-13T10:00:00Z'):
    return {'type': 'BATTLE_EVALUATED', 'source': 'M4', 'ownerId': owner,
            'correlationId': 'trace-1', 'occurredAt': date,
            'payload': {'runId': run, 'benchmarkId': 3, 'agentVersionId': version,
                        'status': 'COMPLETED', 'score': score, 'errorCode': None}}
