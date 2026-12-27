from fastapi.testclient import TestClient

from app.config.settings import Settings
from app.main import create_app
from conftest import battle


def test_events_survive_application_restart(tmp_path):
    config = Settings(database_url=f'sqlite+pysqlite:///{(tmp_path / "persistent.db").as_posix()}', auth_mode='dev', _env_file=None)
    admin = {'X-Dev-User': 'admin', 'X-Dev-Role': 'ADMIN'}
    with TestClient(create_app(config)) as client:
        assert client.post('/api/events', headers=admin, json=battle()).status_code == 201
    with TestClient(create_app(config)) as client:
        history = client.get('/api/history', headers={'X-Dev-User': 'alice'}).json()
        assert len(history) == 1 and history[0]['score'] == 88


def test_deletion_when_policy_explicitly_enabled(client, admin):
    client.app.state.settings.allow_history_delete = True
    for run in [1, 2]:
        assert client.post('/api/events', headers=admin, json=battle(run=run)).status_code == 201
    response = client.request('DELETE', '/api/history', headers=admin, json={'eventIds': ['battle:1'], 'scope': 'platform'})
    assert response.status_code == 204, response.text
    history = client.get('/api/history', headers={'X-Dev-User': 'alice'}).json()
    assert len(history) == 1 and history[0]['id'] == 'battle:2'
    graph = client.get('/api/relations', headers={'X-Dev-User': 'alice'}).json()
    assert graph['edges']
    assert all(edge['evidenceId'] != 'battle:1' for edge in graph['edges'])
