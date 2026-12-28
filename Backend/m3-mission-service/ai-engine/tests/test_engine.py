import os
import json
import tempfile
from uuid import uuid4
from concurrent.futures import ThreadPoolExecutor

temporary = tempfile.TemporaryDirectory()
os.environ['CHECKPOINT_DB'] = temporary.name + '/checkpoints.sqlite'
os.environ['CALLS_DB'] = temporary.name + '/calls.sqlite'
os.environ['M1_MODE'] = 'mock'

from fastapi.testclient import TestClient
import httpx
import pytest
import workflow as w
from main import app

client = TestClient(app)

@pytest.fixture(autouse=True)
def isolated_m1_address(monkeypatch):
    # Ces tests substituent le transport HTTP ; pas de dépendance à un Eureka réel.
    monkeypatch.setenv('M1_BASE_URL', 'http://localhost:8081')

@pytest.fixture(scope='session', autouse=True)
def close_test_database():
    yield
    w.connection.close()
    temporary.cleanup()

def agent(id='a', **extra):
    return dict(id=id, agentId='2', agentVersionId='21', instruction='Analyser', **extra)

def run(stages, execution=None):
    return client.post('/api/orchestrator/execute', json=dict(
        mission_id=1, execution_id=execution or str(uuid4()), instruction='Ventes', stages=stages))

def test_sequence_transmits_outputs_and_rejects_duplicate():
    execution = str(uuid4())
    response = run([agent(), agent('b')], execution)
    assert response.status_code == 200
    data = response.json()
    assert data['status'] == 'COMPLETED'
    assert 'a' in data['state']['outputs']['b']['output']
    assert run([agent()], execution).status_code == 409

def test_pause_resume_and_refusal():
    execution = str(uuid4())
    assert run([dict(kind='approval'), agent()], execution).json()['status'] == 'PAUSED'
    response = client.post(f'/api/orchestrator/executions/{execution}/resume', json={'approved': True})
    assert response.json()['status'] == 'COMPLETED'
    assert client.post(f'/api/orchestrator/executions/{execution}/resume', json={'approved': True}).status_code == 409
    other = str(uuid4())
    run([dict(kind='approval')], other)
    assert client.post(f'/api/orchestrator/executions/{other}/resume', json={'approved': False}).json()['status'] == 'FAILED'

def test_parallel_and_join():
    response = run([dict(kind='parallel', agents=[agent('x'), agent('y')]), agent('synthesis')])
    data = response.json()
    assert data['status'] == 'COMPLETED'
    assert set(data['state']['outputs']) == {'x', 'y', 'synthesis'}


def test_authenticated_delegation_reaches_parallel_workers_without_checkpointing_jwt(monkeypatch):
    monkeypatch.setenv('ORCHESTRATOR_TOKEN', 'test-bridge-key')
    monkeypatch.setattr(w, 'M1_MODE', 'real')
    seen = []
    def post(url, **kwargs):
        seen.append(kwargs['headers'].get('Authorization'))
        assert 'private-user-jwt' not in json.dumps(kwargs['json'])
        return httpx.Response(200, json={'status': 'COMPLETED', 'output': 'Résultat', 'versionId': 21}, request=httpx.Request('POST', url))
    monkeypatch.setattr(w.httpx, 'post', post)
    payload = dict(mission_id=1, execution_id=str(uuid4()), instruction='Addition', stages=[dict(kind='parallel', agents=[agent('x'), agent('y')])])
    headers = {'Authorization': 'Bearer test-bridge-key', 'X-M1-Authorization': 'Bearer private-user-jwt'}
    response = client.post('/api/orchestrator/execute', json=payload, headers=headers)
    assert response.status_code == 200
    assert response.json()['status'] == 'COMPLETED', response.text
    assert seen == ['Bearer private-user-jwt', 'Bearer private-user-jwt']
    assert 'private-user-jwt' not in response.text
    from m1_access import caller_authorization
    assert caller_authorization.get() == ''


def test_delegation_requires_authenticated_java_bridge(monkeypatch):
    monkeypatch.delenv('ORCHESTRATOR_TOKEN', raising=False)
    response = client.post('/api/orchestrator/execute', json={}, headers={'X-M1-Authorization': 'Bearer caller'})
    assert response.status_code == 503
    monkeypatch.setenv('ORCHESTRATOR_TOKEN', 'bridge')
    assert client.post('/api/orchestrator/execute', json={}, headers={'Authorization': 'Bearer wrong'}).status_code == 401

def test_failure_is_not_a_pause(monkeypatch):
    monkeypatch.setattr(w, 'execute_agent', lambda **kwargs: {'status': 'FAILED', 'error': 'M1 indisponible'})
    data = run([agent(), agent('not-run')]).json()
    assert data['status'] == 'FAILED'
    assert 'not-run' not in data['state']['outputs']

def test_review_loop_is_bounded(monkeypatch):
    monkeypatch.setattr(w, 'execute_agent', lambda **kwargs: {'status': 'SUCCESS', 'valid': False, 'output': 'À corriger'})
    data = run([agent(retry_to=0, max_attempts=3)]).json()
    assert data['status'] == 'FAILED'
    assert data['state']['attempts']['a'] == 3

def test_missing_reviewer_contract_fails(monkeypatch):
    monkeypatch.setattr(w, 'execute_agent', lambda **kwargs: {'status': 'SUCCESS', 'output': 'texte non structuré'})
    data = run([agent(retry_to=0)]).json()
    assert data['status'] == 'FAILED'
    assert 'Reviewer' in data['state']['error']

@pytest.mark.parametrize("upstream_status", ["COMPLETED", "SUCCESS"])
def test_real_contract_and_replay_cache(monkeypatch, upstream_status):
    monkeypatch.setattr(w, 'M1_MODE', 'real')
    monkeypatch.setattr(w, 'M1_EXECUTE_URL', '')
    calls=[]
    def post(url, **kwargs):
        calls.append(kwargs)
        assert url.endswith('/api/agents/2/execute')
        assert kwargs['json']['versionId'] == 21
        assert isinstance(kwargs['json']['input'], str)
        assert isinstance(kwargs['json']['context'], dict)
        return httpx.Response(200, json=dict(status=upstream_status, output='{"valid":true}', versionId=21, tokensUsed=17), request=httpx.Request('POST', url))
    monkeypatch.setattr(w.httpx, 'post', post)
    context={'executionId':str(uuid4()), 'callId':'a:1', 'outputs':{}}
    first=w.execute_agent('2', 'Analyser', context, '21')
    second=w.execute_agent('2', 'Analyser', context, '21')
    assert first == second
    assert first['valid'] is True
    assert first['status'] == 'SUCCESS'
    assert first['m1Status'] == upstream_status
    assert first['simulated'] is False
    assert first['tokensUsed'] == 17
    assert len(calls) == 1

def test_versions_and_duplicate_workers_are_validated():
    invalid=agent(); invalid.pop('agentVersionId')
    assert run([invalid]).status_code == 422
    assert run([dict(kind='parallel', agents=[agent('x'), agent('x')])]).status_code == 422


def conditional_stages(sample=80):
    return [
        agent('a', parents=[]),
        dict(id='check', kind='condition', parents=[dict(id='a')],
             condition=dict(variable='score', operator='>=', expected=70, sample=sample)),
        agent('yes-agent', parents=[dict(id='check', branch='yes')]),
        agent('no-agent', parents=[dict(id='check', branch='no')]),
        agent('merge', parents=[dict(id='yes-agent'), dict(id='no-agent')])
    ]


@pytest.mark.parametrize('sample,chosen,skipped', [(80, 'yes-agent', 'no-agent'), (20, 'no-agent', 'yes-agent')])
def test_condition_selects_only_one_branch_and_merges(sample, chosen, skipped):
    response = run(conditional_stages(sample))
    assert response.status_code == 200, response.text
    state = response.json()['state']
    assert state['status'] == 'COMPLETED'
    assert chosen in state['outputs'] and skipped not in state['outputs']
    assert state['skipped_steps'] == [skipped]
    assert 'merge' in state['outputs']
    assert state['control_results']['check']['actual'] == sample


def test_real_condition_reads_json_and_never_uses_sample():
    state = dict(simulated=False, outputs={'42': {'output': '{"score": 85}'}}, executed_steps=['42'])
    assert w.condition_value(dict(variable='score', sample=0), state) == 85
    assert w.condition_value(dict(variable='step-42.score', sample=0), state) == 85
    with pytest.raises(ValueError):
        w.condition_value(dict(variable='missing', sample=100), state)
    state['outputs']['42']['output'] = '{"score": true}'
    with pytest.raises(ValueError):
        w.condition_value(dict(variable='score'), state)


def test_conditions_reject_missing_value_cycles_and_missing_branches():
    stages = conditional_stages(None)
    result = run(stages)
    assert result.json()['status'] == 'FAILED'
    assert 'numérique' in result.json()['state']['error']
    stages = conditional_stages()
    stages[0]['parents'] = [dict(id='merge')]
    assert run(stages).status_code == 422
    assert run(conditional_stages()[:-2]).status_code == 422


@pytest.mark.parametrize('score,branch', [(85, 'yes'), (10, 'no')])
def test_real_mode_routes_from_agent_json_ignoring_opposite_sample(monkeypatch, score, branch):
    monkeypatch.setattr(w, 'M1_MODE', 'real')
    monkeypatch.setattr(w, 'execute_agent', lambda **kwargs: dict(status='SUCCESS', output=json.dumps({'score': score})))
    stages = conditional_stages(0 if score >= 70 else 100)
    data = run(stages).json()
    assert data['status'] == 'COMPLETED'
    assert data['state']['decisions']['check'] == branch
    assert data['state']['control_results']['check']['simulated'] is False
    assert 'merge' in data['state']['outputs']


@pytest.mark.parametrize('output', ['{}', '{"score": null}', '{"score": "85"}', 'pas du JSON', '{"score": true}'])
def test_real_mode_invalid_json_fails_instead_of_using_sample(monkeypatch, output):
    monkeypatch.setattr(w, 'M1_MODE', 'real')
    monkeypatch.setattr(w, 'execute_agent', lambda **kwargs: dict(status='SUCCESS', output=output))
    data = run(conditional_stages(100)).json()
    assert data['status'] == 'FAILED'
    assert 'Condition check' in data['state']['error']
    assert 'merge' not in data['state']['outputs']



def correction_stages(sample=0):
    return [
        agent('fix', parents=[], max_attempts=2),
        agent('review', parents=[dict(id='fix')], max_attempts=2),
        dict(id='check', kind='condition', parents=[dict(id='review')],
             condition=dict(variable='valid', operator='is_true', expected=1, sample=sample,
                            correction=dict(target='fix', maxAttempts=2, steps=['fix', 'review', 'check']))),
        agent('final', parents=[dict(id='check', branch='yes')])
    ]


def test_correction_mock_stops_at_two_total_attempts_and_keeps_history():
    response = run(correction_stages())
    assert response.status_code == 200, response.text
    state = response.json()['state']
    assert state['status'] == 'FAILED'
    assert state['attempts'] == {'fix': 2, 'review': 2}
    assert len(state['results']) == 4
    assert len(state['condition_history']) == 2
    assert '2/2' in state['error']
    assert 'final' not in state['outputs']


def test_correction_real_uses_reviewer_json_then_succeeds_and_passes_feedback(monkeypatch):
    monkeypatch.setattr(w, 'M1_MODE', 'real')
    calls = []
    def execute(**kwargs):
        calls.append(kwargs)
        reviewing = kwargs['agent_id'] == '3'
        review_count = sum(call['agent_id'] == '3' for call in calls)
        output = json.dumps({'valid': review_count >= 2, 'feedback': 'corriger la syntaxe'}) if reviewing else 'print(42)'
        return dict(status='SUCCESS', output=output, tokensUsed=2)
    monkeypatch.setattr(w, 'execute_agent', execute)
    stages = correction_stages(0)
    stages[1]['agentId'] = '3'
    response = run(stages)
    assert response.status_code == 200, response.text
    state = response.json()['state']
    assert state['status'] == 'COMPLETED'
    assert state['attempts']['fix'] == state['attempts']['review'] == 2
    assert state['attempts']['final'] == 1
    assert [row['branch'] for row in state['condition_history']] == ['no', 'yes']
    assert calls[2]['context']['outputs']['review']['output'].find('corriger la syntaxe') >= 0
    assert len({call['context']['callId'] for call in calls}) == 5


def test_correction_first_success_has_no_extra_call_and_unsafe_loops_are_rejected():
    state = run(correction_stages(1)).json()['state']
    assert state['status'] == 'COMPLETED'
    assert state['attempts'] == {'fix': 1, 'review': 1, 'final': 1}
    stages = correction_stages()
    stages[2]['condition']['correction']['maxAttempts'] = 3
    assert run(stages).status_code == 422
    stages = correction_stages()
    stages[2]['condition']['correction']['target'] = 'final'
    assert run(stages).status_code == 422



def generation_request():
    return dict(mission_id=1, instruction='Planifier un voyage', router_agent_id='1', router_version_id='11',
                catalogue=[dict(id='2', name='Planificateur', versions=['21'])], max_steps=3)


def test_generation_requires_real_router_and_accepts_only_catalogue_agents(monkeypatch):
    request = generation_request()
    assert client.post('/api/orchestrator/generate', json=request).status_code == 503
    monkeypatch.setattr(w, 'M1_MODE', 'real')
    generated = dict(agents=[dict(name='Planifier', agentId='2', agentVersionId='21', instruction='Proposer les étapes du voyage')])
    monkeypatch.setattr(w, 'execute_agent', lambda *args, **kwargs: dict(status='SUCCESS', output=json.dumps(generated)))
    response = client.post('/api/orchestrator/generate', json=request)
    assert response.status_code == 200, response.text
    assert response.json()['steps'][0]['agentVersionId'] == '21'
    generated['agents'][0]['agentVersionId'] = '999'
    assert client.post('/api/orchestrator/generate', json=request).status_code == 502


def test_generation_rejects_malformed_json_or_too_many_steps(monkeypatch):
    monkeypatch.setattr(w, 'M1_MODE', 'real')
    monkeypatch.setattr(w, 'execute_agent', lambda *args, **kwargs: dict(status='SUCCESS', output='pas du JSON'))
    assert client.post('/api/orchestrator/generate', json=generation_request()).status_code == 502
    generated = dict(agents=[dict(name='Planifier', agentId='2', agentVersionId='21', instruction='Voyage')] * 4)
    monkeypatch.setattr(w, 'execute_agent', lambda *args, **kwargs: dict(status='SUCCESS', output=json.dumps(generated)))
    assert client.post('/api/orchestrator/generate', json=generation_request()).status_code == 502


def test_internal_authentication_protects_api_but_not_health(monkeypatch):
    monkeypatch.setenv('ORCHESTRATOR_TOKEN', 'unit-test-token')
    assert client.get('/health').status_code == 200
    assert client.get('/api/orchestrator/executions/missing').status_code == 401
    assert client.get('/api/orchestrator/executions/missing', headers={'Authorization': 'Bearer wrong'}).status_code == 401
    assert client.get('/api/orchestrator/executions/missing', headers={'Authorization': 'Bearer unit-test-token'}).status_code == 404


def test_mock_long_sequence_does_not_duplicate_all_previous_output_text():
    stages = [agent(str(index)) for index in range(12)]
    data = run(stages).json()
    assert data['status'] == 'COMPLETED'
    assert len(data['state']['results']) == 12
    assert all(len(result['output']['output']) < 1000 for result in data['state']['results'])


@pytest.mark.parametrize('payload', [
    {'status': 'FAILED', 'output': 'not a success', 'versionId': 21},
    {'status': 'RUNNING', 'output': 'not finished', 'versionId': 21},
    {'status': 'COMPLETED', 'output': ' ', 'versionId': 21},
    {'status': 'COMPLETED', 'output': 'ok', 'versionId': 22},
    [],
])
def test_real_m1_invalid_response_never_becomes_success(monkeypatch, payload):
    monkeypatch.setattr(w, 'M1_MODE', 'real')
    monkeypatch.setattr(w.httpx, 'post', lambda url, **kwargs: httpx.Response(
        200, json=payload, request=httpx.Request('POST', url)))
    result = w.execute_agent('2', 'Analyse', {'executionId': str(uuid4()), 'callId': 'invalid:1'}, '21')
    assert result['status'] == 'FAILED'
    assert result['simulated'] is False
    assert result['error']


@pytest.mark.parametrize('http_status', [403, 503])
def test_real_m1_http_failure_is_explicit_without_mock_fallback(monkeypatch, http_status):
    monkeypatch.setattr(w, 'M1_MODE', 'real')
    monkeypatch.setattr(w.httpx, 'post', lambda url, **kwargs: httpx.Response(
        http_status, json={'message': 'private upstream details'}, request=httpx.Request('POST', url)))
    result = w.execute_agent('2', 'Analyse', {'executionId': str(uuid4()), 'callId': 'failed:1'}, '21')
    assert result['status'] == 'FAILED'
    assert result['simulated'] is False
    assert f'HTTP {http_status}' in result['error']
    assert 'private upstream details' not in result['error']


def test_m1_completed_contract_runs_sequential_graph_and_transmits_output(monkeypatch):
    monkeypatch.setattr(w, 'M1_MODE', 'real')
    calls = []
    def post(url, **kwargs):
        calls.append(kwargs['json'])
        return httpx.Response(200, json={
            'status': 'COMPLETED', 'versionId': 21,
            'output': 'analysis from M1' if len(calls) == 1 else 'final synthesis',
            'tokensUsed': 7, 'durationMs': 1
        }, request=httpx.Request('POST', url))
    monkeypatch.setattr(w.httpx, 'post', post)
    response = run([agent('analysis'), agent('synthesis')])
    assert response.status_code == 200
    result = response.json()
    assert result['status'] == 'COMPLETED'
    assert result['simulated'] is False
    assert 'analysis from M1' in calls[1]['input']
    assert result['state']['outputs']['synthesis']['output'] == 'final synthesis'


def test_generation_router_is_not_a_worker_and_cannot_select_itself(monkeypatch):
    monkeypatch.setattr(w, 'M1_MODE', 'real')
    request = generation_request()
    request['catalogue'].append(dict(id='1', name='Router', versions=['11']))
    calls=[]
    def generate(agent_id, instruction, context, version_id):
        calls.append(instruction)
        return dict(status='SUCCESS', output=json.dumps(dict(agents=[dict(name='Task', agentId='1', agentVersionId='11', instruction='Task')])))
    monkeypatch.setattr(w, 'execute_agent', generate)
    assert client.post('/api/orchestrator/generate', json=request).status_code == 502
    assert '"name": "Router"' not in calls[0]


def test_generation_requires_a_worker_besides_router(monkeypatch):
    monkeypatch.setattr(w, 'M1_MODE', 'real')
    request=generation_request()
    request['catalogue']=[dict(id='1',name='Router',versions=['11'])]
    monkeypatch.setattr(w, 'execute_agent', lambda *args, **kwargs: pytest.fail('No model call without workers'))
    assert client.post('/api/orchestrator/generate',json=request).status_code == 503


def design_request():
    return dict(mission_id=1,instruction='Add budget specialist to current plan',router_agent_id='1',router_version_id='11',
        catalogue=[dict(id='2',name='Planner',description='Travel planning',versions=[dict(id='21',model='model',systemPrompt='Plans trips')])],
        canvas=dict(steps=[dict(name='Existing plan',instruction='Keep my dates',inputMapping='My budget is 500')],edges=[]),max_steps=5,max_new_agents=3)


def blueprint_plan():
    return dict(newAgents=[dict(key='budget',name='Budget expert',description='Checks travel costs',systemPrompt='You are a travel budget expert')],
        steps=[dict(name='Plan',agentId='2',agentVersionId='21',instruction='Plan trip'),dict(name='Budget',agentKey='budget',instruction='Check costs')])


def test_design_uses_canvas_and_proposes_missing_agent_without_creating_it(monkeypatch):
    monkeypatch.setattr(w,'M1_MODE','real')
    calls=[]
    def execute(*args,**kwargs):
        calls.append(args)
        return dict(status='SUCCESS',output=json.dumps(blueprint_plan()))
    monkeypatch.setattr(w,'execute_agent',execute)
    response=client.post('/api/orchestrator/design',json=design_request())
    assert response.status_code==200,response.text
    assert response.json()['newAgents'][0]['key']=='budget'
    assert response.json()['steps'][1]['agentKey']=='budget'
    assert 'My budget is 500' in calls[0][1]
    assert 'Existing plan' in calls[0][1]
    assert len(calls)==1


@pytest.mark.parametrize('invalid', ['unknown_existing','unknown_key','duplicate_key','mixed_ref','injected_model','over_limit'])
def test_design_rejects_invalid_agent_creation_plan(monkeypatch,invalid):
    monkeypatch.setattr(w,'M1_MODE','real')
    plan=blueprint_plan()
    if invalid=='unknown_existing':plan['steps'][0]['agentVersionId']='999'
    elif invalid=='unknown_key':plan['steps'][1]['agentKey']='other'
    elif invalid=='duplicate_key':plan['newAgents'].append(dict(plan['newAgents'][0]))
    elif invalid=='mixed_ref':plan['steps'][1]['agentId']='2'
    elif invalid=='injected_model':plan['newAgents'][0]['provider']='arbitrary-provider'
    elif invalid=='over_limit':plan['steps']=plan['steps']*3
    monkeypatch.setattr(w,'execute_agent',lambda *args,**kwargs:dict(status='SUCCESS',output=json.dumps(plan)))
    assert client.post('/api/orchestrator/design',json=design_request()).status_code==502


def test_unused_agent_definitions_are_removed_without_blocking_valid_existing_steps(monkeypatch):
    monkeypatch.setattr(w,'M1_MODE','real')
    plan=blueprint_plan();plan['steps']=plan['steps'][:1]
    monkeypatch.setattr(w,'execute_agent',lambda *args,**kwargs:dict(status='SUCCESS',output=json.dumps(plan)))
    response=client.post('/api/orchestrator/design',json=design_request())
    assert response.status_code==200,response.text
    assert response.json()['newAgents']==[] and response.json()['steps'][0]['agentId']=='2'


def test_provider_quota_is_reported_as_provider_failure_not_invalid_plan(monkeypatch):
    monkeypatch.setattr(w,'M1_MODE','real')
    monkeypatch.setattr(w,'execute_agent',lambda *args,**kwargs:dict(status='FAILED',errorCode='PROVIDER_QUOTA_EXCEEDED',error='private details'))
    response=client.post('/api/orchestrator/design',json=design_request())
    assert response.status_code==502
    assert response.json()['detail']['code']=='ROUTER_PROVIDER_QUOTA'
    assert 'private details' not in response.text


def test_m1_timeout_keeps_a_safe_distinct_error_code(monkeypatch):
    monkeypatch.setattr(w,'M1_MODE','real')
    def fail(*args,**kwargs):raise httpx.ReadTimeout('private upstream details')
    monkeypatch.setattr(w.httpx,'post',fail)
    result=w.execute_agent('2','Task',{'executionId':str(uuid4()),'callId':'timeout'},'21')
    assert result['status']=='FAILED' and result['errorCode']=='TIMEOUT'
    assert 'private upstream details' not in result['error']


def test_design_can_start_with_empty_catalogue_and_requires_real_mode(monkeypatch):
    request=design_request();request['catalogue']=[]
    plan=blueprint_plan();plan['steps']=plan['steps'][1:]
    assert client.post('/api/orchestrator/design',json=request).status_code==503
    monkeypatch.setattr(w,'M1_MODE','real')
    monkeypatch.setattr(w,'execute_agent',lambda *args,**kwargs:dict(status='SUCCESS',output=json.dumps(plan)))
    assert client.post('/api/orchestrator/design',json=request).status_code==200


def test_design_canonicalizes_camel_case_keys_for_three_specialists(monkeypatch):
    monkeypatch.setattr(w,'M1_MODE','real')
    plan=dict(newAgents=[dict(key=key,name=key,description='Specialist role',systemPrompt='Follow the task')
                        for key in ['analysteBesoin','developpeurPython','verificateurCode']],
              steps=[dict(name=key,agentKey=key,instruction='Preserve A=2 and B=3')
                     for key in ['analysteBesoin','developpeurPython','verificateurCode']])
    monkeypatch.setattr(w,'execute_agent',lambda *args,**kwargs:dict(status='SUCCESS',output=json.dumps(plan)))
    response=client.post('/api/orchestrator/design',json=design_request())
    assert response.status_code==200,response.text
    assert [item['key'] for item in response.json()['newAgents']]==['analystebesoin','developpeurpython','verificateurcode']
    assert [item['agentKey'] for item in response.json()['steps']]==['analystebesoin','developpeurpython','verificateurcode']


def test_design_rejects_keys_that_collide_after_normalization(monkeypatch):
    monkeypatch.setattr(w,'M1_MODE','real')
    plan=blueprint_plan();plan['newAgents'].append({**plan['newAgents'][0],'key':'Budget'})
    monkeypatch.setattr(w,'execute_agent',lambda *args,**kwargs:dict(status='SUCCESS',output=json.dumps(plan)))
    assert client.post('/api/orchestrator/design',json=design_request()).status_code==502


@pytest.mark.parametrize('message',['bonjour','dddd','dnjncjnds','je t aime','rapport'])
def test_design_returns_model_clarification_for_vague_or_unrelated_messages(monkeypatch,message):
    monkeypatch.setattr(w,'M1_MODE','real')
    calls=[]
    def execute(*args,**kwargs):
        calls.append(args)
        return dict(status='SUCCESS',output=json.dumps(dict(requiresClarification=True,reply='Ce chat sert à créer une mission. Quel est votre objectif ?',newAgents=[],steps=[])))
    monkeypatch.setattr(w,'execute_agent',execute)
    request=design_request();request['instruction']=message
    request['history']=[dict(role='assistant',content='Quel est le sujet du rapport ?')]
    response=client.post('/api/orchestrator/design',json=request)
    assert response.status_code==200,response.text
    assert response.json()['requiresClarification'] is True
    assert response.json()['newAgents']==[] and response.json()['steps']==[]
    assert len(calls)==1 and 'Quel est le sujet du rapport ?' in calls[0][1]


def test_clarification_cannot_create_agents(monkeypatch):
    monkeypatch.setattr(w,'M1_MODE','real')
    plan=blueprint_plan();plan['requiresClarification']=True;plan['reply']='Question'
    monkeypatch.setattr(w,'execute_agent',lambda *args,**kwargs:dict(status='SUCCESS',output=json.dumps(plan)))
    assert client.post('/api/orchestrator/design',json=design_request()).status_code==502


def test_design_repairs_invalid_reference_before_returning_plan(monkeypatch):
    monkeypatch.setattr(w,'M1_MODE','real')
    invalid=blueprint_plan();invalid['steps'][0]={'name':'Plan','instruction':'Plan trip','agentKey':'nonexistent'}
    calls=[]
    def execute(*args,**kwargs):
        calls.append(args)
        return dict(status='SUCCESS',output=json.dumps(invalid if len(calls)==1 else blueprint_plan()))
    monkeypatch.setattr(w,'execute_agent',execute)
    response=client.post('/api/orchestrator/design',json=design_request())
    assert response.status_code==200,response.text
    assert len(calls)==2 and 'nonexistent' in calls[1][1] and 'Correction obligatoire' in calls[1][1]
    assert calls[0][2]['callId'] != calls[1][2]['callId']
    assert response.json()['steps'][0]['agentId']=='2'


@pytest.mark.parametrize('message',['planifier un voyage','générer un rapport','traduire un texte','combien font 8 fois 7'])
def test_design_understands_general_short_requests_before_selecting_agents(monkeypatch,message):
    monkeypatch.setattr(w,'M1_MODE','real')
    calls=[]
    def execute(*args,**kwargs):
        calls.append(args)
        output={'actionable':True,'reply':''} if len(calls)==1 else blueprint_plan()
        return dict(status='SUCCESS',output=json.dumps(output))
    monkeypatch.setattr(w,'execute_agent',execute)
    request=design_request();request['instruction']=message
    response=client.post('/api/orchestrator/design',json=request)
    assert response.status_code==200,response.text
    assert len(calls)==2 and calls[0][2]['callId']=='intent'
    assert 'newAgents' in response.json() and response.json()['steps']


def test_design_chat_intent_does_not_generate_or_create_agents(monkeypatch):
    monkeypatch.setattr(w,'M1_MODE','real')
    calls=[]
    def execute(*args,**kwargs):
        calls.append(args)
        return dict(status='SUCCESS',output=json.dumps({'actionable':False,'reply':'Quel objectif souhaitez-vous réaliser ?'}))
    monkeypatch.setattr(w,'execute_agent',execute)
    response=client.post('/api/orchestrator/design',json=design_request())
    assert response.status_code==200 and response.json()['requiresClarification']
    assert len(calls)==1 and response.json()['newAgents']==[]


def test_design_does_not_reuse_an_agent_without_system_instructions(monkeypatch):
    monkeypatch.setattr(w,'M1_MODE','real')
    request=design_request();request['catalogue'][0]['versions'][0]['systemPrompt']=''
    plan=blueprint_plan();plan['steps']=plan['steps'][1:]
    prompts=[]
    def execute(*args,**kwargs):
        prompts.append(args[1]);return dict(status='SUCCESS',output=json.dumps(plan))
    monkeypatch.setattr(w,'execute_agent',execute)
    response=client.post('/api/orchestrator/design',json=request)
    assert response.status_code==200,response.text
    assert 'Travel planning' not in prompts[0]


@pytest.mark.parametrize('kind',['request','unintelligible','greeting','interface_help'])
def test_message_category_routes_any_request_and_handles_empty_chat_reply(monkeypatch,kind):
    monkeypatch.setattr(w,'M1_MODE','real')
    calls=[]
    def execute(*args,**kwargs):
        calls.append(args)
        return dict(status='SUCCESS',output=json.dumps({'kind':kind,'reply':''} if len(calls)==1 else blueprint_plan()))
    monkeypatch.setattr(w,'execute_agent',execute)
    response=client.post('/api/orchestrator/design',json=design_request())
    assert response.status_code==200,response.text
    assert len(calls)==(2 if kind=='request' else 1)
    if kind!='request': assert response.json()['requiresClarification'] and response.json()['reply']


def test_fresh_mission_defines_specialists_instead_of_borrowing_unrelated_catalogue_agents(monkeypatch):
    monkeypatch.setattr(w,'M1_MODE','real')
    request=design_request();request['canvas']={'steps':[],'edges':[]}
    plan=blueprint_plan();plan['steps']=plan['steps'][1:]
    prompts=[]
    def execute(*args,**kwargs):
        prompts.append(args[1]);return dict(status='SUCCESS',output=json.dumps(plan))
    monkeypatch.setattr(w,'execute_agent',execute)
    response=client.post('/api/orchestrator/design',json=request)
    assert response.status_code==200,response.text
    assert 'Travel planning' not in prompts[0]
    assert response.json()['newAgents'] and response.json()['steps'][0]['agentKey']=='budget'


def test_repeated_letter_noise_does_not_create_a_mission_even_if_model_misclassifies(monkeypatch):
    monkeypatch.setattr(w,'M1_MODE','real')
    calls=[]
    def execute(*args,**kwargs):
        calls.append(args);return dict(status='SUCCESS',output=json.dumps({'kind':'request','reply':''}))
    monkeypatch.setattr(w,'execute_agent',execute)
    request=design_request();request['instruction']='dddd'
    response=client.post('/api/orchestrator/design',json=request)
    assert response.status_code==200 and response.json()['requiresClarification']
    assert response.json()['steps']==[] and len(calls)==1


@pytest.mark.parametrize('count,expected_status',[(10,200),(11,502)])
def test_design_supports_ten_specialists_and_rejects_excess(monkeypatch,count,expected_status):
    monkeypatch.setattr(w,'M1_MODE','real')
    request=design_request();request['max_steps']=20;request['max_new_agents']=10
    plan=dict(newAgents=[dict(key=f'role{i}',name=f'Specialist {i}',description=f'Role {i}',systemPrompt=f'You are specialist {i}') for i in range(count)],
              steps=[dict(name=f'Task {i}',agentKey=f'role{i}',instruction=f'Perform task {i}') for i in range(count)])
    monkeypatch.setattr(w,'execute_agent',lambda *args,**kwargs:dict(status='SUCCESS',output=json.dumps(plan)))
    response=client.post('/api/orchestrator/design',json=request)
    assert response.status_code==expected_status,response.text
    if count==10: assert len(response.json()['newAgents'])==10


@pytest.mark.parametrize('count',[1,3,5])
def test_design_preserves_adaptive_role_count_and_repairs_collapsed_plan(monkeypatch,count):
    monkeypatch.setattr(w,'M1_MODE','real')
    request=design_request();request['canvas']={'steps':[],'edges':[]}
    request['max_steps']=20;request['max_new_agents']=10
    plan=dict(newAgents=[dict(key=f'role{i}',name=f'Specialist {i}',description=f'Role {i}',systemPrompt=f'You are specialist {i}') for i in range(count)],
              steps=[dict(name=f'Task {i}',agentKey=f'role{i}',instruction=f'Perform task {i}') for i in range(count)])
    collapsed={**plan,'steps':plan['steps'][:1]}
    responses=iter([dict(kind='request',reply='',roles=[f'Role {i}' for i in range(count)]),collapsed,plan])
    prompts=[]
    def execute(*args,**kwargs):
        prompts.append(args[1])
        return dict(status='SUCCESS',output=json.dumps(next(responses)))
    monkeypatch.setattr(w,'execute_agent',execute)
    response=client.post('/api/orchestrator/design',json=request)
    assert response.status_code==200,response.text
    assert len(response.json()['steps'])==count
    assert len(response.json()['newAgents'])==count
    assert len(prompts)==(2 if count==1 else 3)
