import httpx
import pytest
import m1_access


def test_discovery_selects_only_up_instance(monkeypatch):
    monkeypatch.delenv('M1_BASE_URL', raising=False)
    def get(url, **kwargs):
        assert url.endswith('/apps/agent-service')
        return httpx.Response(200, json={'application': {'instance': [
            {'status': 'DOWN', 'ipAddr': '127.0.0.1', 'port': {'$': 9999}},
            {'status': 'UP', 'ipAddr': '127.0.0.1', 'port': {'$': 8081, '@enabled': 'true'}}]}}, request=httpx.Request('GET', url))
    monkeypatch.setattr(m1_access.httpx, 'get', get)
    assert m1_access.agent_url(42) == 'http://127.0.0.1:8081/api/agents/42/execute'


def test_no_up_instance_fails_explicitly(monkeypatch):
    monkeypatch.delenv('M1_BASE_URL', raising=False)
    monkeypatch.setattr(m1_access.httpx, 'get', lambda url, **kwargs: httpx.Response(200,
        json={'application': {'instance': []}}, request=httpx.Request('GET', url)))
    with pytest.raises(RuntimeError, match='UP'):
        m1_access.agent_url(42)
