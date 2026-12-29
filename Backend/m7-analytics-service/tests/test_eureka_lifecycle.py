from uuid import uuid4

from unittest.mock import AsyncMock, patch

from fastapi.testclient import TestClient

from app.config.settings import Settings
from app.main import create_app


def test_info_and_eureka_urls_follow_the_advertised_instance():
    settings = Settings(mongodb_uri=f'mongomock://{uuid4()}', auth_mode='dev',
                        eureka_enabled=True, service_host='127.0.0.1', service_port=18087,
                        collection_enabled=False, _env_file=None)
    with patch('py_eureka_client.eureka_client.init_async', new_callable=AsyncMock) as init, \
            patch('py_eureka_client.eureka_client.stop_async', new_callable=AsyncMock) as stop:
        with TestClient(create_app(settings)) as client:
            response = client.get('/info')
            assert response.status_code == 200
            assert response.json()['app']['name'] == 'm7-analytics-service'
            assert response.json()['app']['version'] == '1.0.0'
            assert client.get('/health').status_code == 200
            init.assert_awaited_once()
            config = init.await_args.kwargs
            assert config['instance_port'] == 18087
            assert config['health_check_url'] == 'http://127.0.0.1:18087/health'
            assert config['status_page_url'] == 'http://127.0.0.1:18087/info'
            stop.assert_not_awaited()
        stop.assert_awaited_once()


def test_swagger_loads_its_schema_and_calls_through_the_gateway(client):
    docs = client.get('/docs')
    assert docs.status_code == 200
    assert '/m7/openapi.json' in docs.text
    schema = client.get('/m7/openapi.json')
    assert schema.status_code == 200
    assert {'url': '/m7'} in schema.json()['servers']
    assert '/api/analysis' in schema.json()['paths']
    assert schema.json()['components']['securitySchemes']['KeycloakBearer']['scheme'] == 'bearer'
    assert {'KeycloakBearer': []} in schema.json()['paths']['/api/history']['get']['security']
