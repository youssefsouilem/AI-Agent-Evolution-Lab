from conftest import battle


def test_health(client):
    response = client.get('/health')
    assert response.status_code == 200
    assert response.json()['database'] == 'UP'


def test_auth_and_problem_details(client):
    response = client.get('/api/history')
    assert response.status_code == 401
    assert response.headers['content-type'].startswith('application/problem+json')
    assert {'title', 'status', 'detail', 'instance', 'error', 'message'} <= response.json().keys()


def test_idempotency_and_ownership(client, admin):
    first = client.post('/api/events', json=battle(), headers=admin)
    assert first.status_code == 201, first.text
    assert first.json()['created'] is True
    again = client.post('/api/events', json=battle(), headers=admin)
    assert again.json()['created'] is False
    alice = {'X-Dev-User': 'alice'}
    bob = {'X-Dev-User': 'bob'}
    assert len(client.get('/api/history', headers=alice).json()) == 1
    assert client.get('/api/history', headers=bob).json() == []
    assert client.get('/api/history?scope=platform', headers=alice).status_code == 403
    assert client.get('/api/audit', headers=alice).status_code == 403
    assert client.get('/api/relations', headers=bob).json() == {'nodes': [], 'edges': []}
    conflict = battle(score=20)
    assert client.post('/api/events', json=conflict, headers=admin).status_code == 409


def test_invalid_events(client, admin):
    assert client.post('/api/events', json={'type': 'UNKNOWN', 'payload': {}}, headers=admin).status_code == 422
    invalid = battle(score=101)
    assert client.post('/api/events', json=invalid, headers=admin).status_code == 422
    invalid = battle()
    invalid['occurredAt'] = '2026-12-13T10:00:00'
    assert client.post('/api/events', json=invalid, headers=admin).status_code == 422


def test_regression_and_compare(client, admin):
    for index, score in enumerate([90, 90, 90, 90, 90, 79], 1):
        result = client.post('/api/events', json=battle(run=index, score=score, date=f'2026-12-13T10:0{index}:00Z'), headers=admin)
        assert result.status_code == 201, result.text
    alice = {'X-Dev-User': 'alice'}
    response = client.get('/api/alerts', headers=alice)
    assert response.status_code == 200
    assert response.json()[0]['drop'] == 11
    assert response.json()[0]['runId'] == 6
    comparison = client.get('/api/compare?a=3&b=4', headers=alice).json()
    assert comparison['a']['count'] == 6
    assert comparison['b']['averageScore'] is None


def test_exact_threshold_is_not_regression(client, admin):
    for index, score in enumerate([90, 90, 90, 90, 90, 80], 1):
        client.post('/api/events', json=battle(run=index, score=score, date=f'2026-12-13T10:0{index}:00Z'), headers=admin)
    assert client.get('/api/alerts', headers={'X-Dev-User': 'alice'}).json() == []


def test_safety_and_annotation(client, admin):
    message = {'eventId': 'safety-1', 'type': 'SAFETY_TEST_COMPLETED', 'ownerId': 'alice',
               'payload': {'agentVersionId': 3, 'type': 'PROMPT_INJECTION', 'verdict': 'FAIL', 'engine': 'jguardrails', 'errorCode': None}}
    assert client.post('/api/events', headers=admin, json=message).status_code == 201
    assert client.patch('/api/audit/safety-1/annotation', json={'annotation': 'À vérifier'}, headers=admin).status_code == 204
    event = client.get('/api/history', headers={'X-Dev-User': 'alice'}).json()[0]
    assert event['annotation'] == 'À vérifier'
    assert event['verdict'] == 'FAIL'
    assert client.patch('/api/audit/safety-1/annotation', json={'annotation': 'note'}, headers={'X-Dev-User': 'alice'}).status_code == 403


def test_m6_anomaly_events_remain_available_via_rest(client, admin):
    source = {'service': 'M6', 'eventTypes': ['ANOMALY_DETECTED'], 'enabled': True}
    assert client.post('/api/sources', json=source, headers=admin).status_code == 201
    event = {
        'eventId': 'c40e587f-4d7f-4c70-95c8-55f199a7d6e0',
        'type': 'ANOMALY_DETECTED',
        'source': 'M6',
        'occurredAt': '2026-12-28T15:00:00Z',
        'payload': {
            'anomalyCheckId': 9, 'executionId': 77, 'agentId': 5, 'agentVersionId': 3,
            'executionStatus': 'SUCCESS', 'severity': 'CRITICAL', 'reason': 'EXCESSIVE_RETRIES',
            'anomalyScore': 0.85, 'blocking': True, 'detectionSource': 'RULE',
            'checkedAt': '2026-12-28T15:00:00Z',
        },
    }
    response = client.post('/api/events', json=event, headers=admin)
    assert response.status_code == 201, response.text
    assert response.json()['created'] is True
    assert client.post('/api/events', json=event, headers=admin).json()['created'] is False
    assert client.get('/api/audit?type=ANOMALY_DETECTED', headers=admin).json()[0]['payload']['executionId'] == 77


def test_sources_crud(client, admin):
    payload = {'service': 'M1', 'endpoint': '/api/events', 'eventTypes': ['AGENT_CREATED'], 'enabled': True}
    created = client.post('/api/sources', json=payload, headers=admin)
    assert created.status_code == 201, created.text
    identifier = created.json()['id']
    assert client.post('/api/sources', json=payload, headers=admin).status_code == 409
    payload['enabled'] = False
    assert client.put(f'/api/sources/{identifier}', json=payload, headers=admin).json()['enabled'] is False
    event = {'source': 'M1', 'eventId': 'agent-1', 'type': 'AGENT_CREATED', 'ownerId': 'alice', 'payload': {'agentId': 1}}
    assert client.post('/api/events', json=event, headers=admin).status_code == 422
    payload['enabled'] = True
    client.put(f'/api/sources/{identifier}', json=payload, headers=admin)
    assert client.post('/api/events', json=event, headers=admin).status_code == 201
    assert client.delete(f'/api/sources/{identifier}', headers=admin).status_code == 204


def test_graph_and_manual_proofs(client, admin):
    client.post('/api/events', json=battle(), headers=admin)
    graph = client.get('/api/relations?scope=platform', headers=admin).json()
    assert graph['nodes'] and graph['edges']
    nodes = graph['nodes']
    payload = {'source': nodes[0]['id'], 'target': nodes[1]['id'], 'label': 'lié à', 'evidenceId': 'absent', 'provenance': 'manual'}
    assert client.post('/api/relations', json=payload, headers=admin).status_code == 404
    payload['evidenceId'] = 'battle:1'
    created = client.post('/api/relations', json=payload, headers=admin)
    assert created.status_code == 201, created.text
    identifier = created.json()['id']
    payload['label'] = 'correction justifiée'
    assert client.put(f'/api/relations/{identifier}', json=payload, headers=admin).status_code == 200
    assert client.post('/api/relations/rebuild', headers=admin).status_code == 204
    rebuilt = client.get('/api/relations?scope=platform', headers=admin).json()
    assert any(edge['id'] == identifier for edge in rebuilt['edges'])
    assert client.delete(f'/api/relations/{identifier}', headers=admin).status_code == 204


def test_reports_proofs_and_ownership(client, admin):
    client.post('/api/events', json=battle(), headers=admin)
    payload = {'title': 'Bilan', 'question': 'Résultats ?', 'answer': 'Score 88', 'evidence': [{'eventId': 'battle:1', 'summary': 'Évaluation'}]}
    assert client.post('/api/reports', json=payload, headers={'X-Dev-User': 'bob'}).status_code == 403
    created = client.post('/api/reports', json=payload, headers={'X-Dev-User': 'alice'})
    assert created.status_code == 201, created.text
    identifier = created.json()['id']
    assert client.get('/api/reports', headers={'X-Dev-User': 'bob'}).json() == []
    assert client.delete(f'/api/reports/{identifier}', headers={'X-Dev-User': 'bob'}).status_code == 403
    assert client.delete(f'/api/reports/{identifier}', headers={'X-Dev-User': 'alice'}).status_code == 204


def test_no_fake_ai_and_retention(client, admin):
    client.post('/api/events', json=battle(), headers=admin)
    assert client.post('/api/analysis', json={'question': 'Mes résultats', 'scope': 'mine'}, headers={'X-Dev-User': 'alice'}).status_code == 503
    assert client.request('DELETE', '/api/history', json={'eventIds': ['battle:1'], 'scope': 'platform'}, headers=admin).status_code == 403
