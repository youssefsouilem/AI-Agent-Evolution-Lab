package tn.esprit.mission;

import com.fasterxml.jackson.databind.*;
import java.util.*;
import org.junit.jupiter.api.*;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.mission.dto.*;
import tn.esprit.mission.entity.*;
import tn.esprit.mission.repository.*;
import tn.esprit.mission.service.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AutomaticWorkflowServiceTest {
    MissionService missions=mock(MissionService.class);
    MissionExecutionRepository executions=mock(MissionExecutionRepository.class);
    AgentCatalogService catalogue=mock(AgentCatalogService.class);
    OrchestratorClient engine=mock(OrchestratorClient.class);
    M1ProvisioningClient m1=mock(M1ProvisioningClient.class);
    WorkflowService workflows=mock(WorkflowService.class);
    WorkflowProposalRepository proposals=mock(WorkflowProposalRepository.class);
    OrchestrationSettingsService settings=mock(OrchestrationSettingsService.class);
    ObjectMapper mapper=new ObjectMapper();
    Map<String,WorkflowProposal> stored=new HashMap<>();
    AutomaticWorkflowService service;
    String plan="""
      {"newAgents":[{"key":"budget","name":"Budget specialist","description":"Checks budget","systemPrompt":"You are a budget specialist"}],
       "steps":[{"name":"Plan","agentId":"2","agentVersionId":"21","instruction":"Plan trip"},{"name":"Check budget","agentKey":"budget","instruction":"Check costs"}]}
      """;
    @BeforeEach void setup() throws Exception {
        var mission=new Mission();mission.setId(42L);when(missions.get(42L)).thenReturn(mission);
        when(executions.findByMissionIdOrderByIdDesc(42L)).thenReturn(List.of());
        when(m1.callerKey()).thenReturn("user-a");when(engine.enabled()).thenReturn(true);
        when(settings.get()).thenReturn(new OrchestrationSettingsDto(3,300,30,30,2,true));
        when(catalogue.getAgents()).thenReturn(List.of(
            new AgentDTO(1L,"Router","Technical","ACTIVE",List.of(new AgentVersionResponse(11L,1,"model","",true,null))),
            new AgentDTO(2L,"Planner","Plans trips","ACTIVE",List.of(new AgentVersionResponse(21L,1,"model","",true,null)))));
        when(engine.design(anyMap())).thenReturn(mapper.readTree(plan));
        when(proposals.save(any())).thenAnswer(call->{WorkflowProposal p=call.getArgument(0);stored.put(p.id,p);return p;});
        when(proposals.findById(anyString())).thenAnswer(call->Optional.ofNullable(stored.get(call.getArgument(0))));
        when(workflows.get(42L)).thenReturn(new WorkflowResponse(List.of(),List.of()));
        when(workflows.replace(eq(42L),any(),anyString())).thenReturn(new WorkflowResponse(List.of(),List.of()));
        doReturn(mapper.readTree("{\"budget\":{\"agentId\":\"3\",\"agentVersionId\":\"31\"}}" )).when(m1).provision(any());
        service=new AutomaticWorkflowService(missions,executions,catalogue,engine,m1,workflows,proposals,settings,mapper,"1","11","openrouter","openai/gpt-4o-mini");
    }
    String propose() {return service.propose(42L,"Add budget specialist",new WorkflowRequest(List.of(),List.of())).path("proposalId").asText();}
    @Test void realUserRequestIsSavedWithWorkflowAsMissionObjective() {
        String objective="Calcule 12 + 8 et fournis le résultat.";
        var response=service.propose(42L,objective,new WorkflowRequest(List.of(),List.of()));
        assertEquals(objective,response.path("plan").path("missionObjective").asText());
        service.apply(42L,response.path("proposalId").asText());
        verify(workflows).replace(eq(42L),any(),eq(objective));
    }
    @Test void incompleteTaskCannotCreateAgentsEvenWhenRouterInventsAPlan() {
        var response=service.propose(42L,"du",new WorkflowRequest(List.of(),List.of()));
        assertTrue(response.path("requiresClarification").asBoolean());assertTrue(stored.isEmpty());
        verify(m1,never()).provision(any());
    }
    @Test void changedObjectiveDuringPlanningIsNotOverwrittenOrProvisioned() {
        String id=propose();missions.get(42L).setObjective("Une nouvelle tâche utilisateur");
        assertThrows(IllegalArgumentException.class,()->service.apply(42L,id));verify(m1,never()).provision(any());
    }
    @Test void tenSpecialistsCanBePlannedAndSavedButElevenAreRejected() throws Exception {
        var plan=mapper.createObjectNode();var specs=plan.putArray("newAgents");var steps=plan.putArray("steps");
        var references=mapper.createObjectNode();
        for(int i=0;i<10;i++) {
            specs.addObject().put("key","role"+i).put("name","Specialist "+i).put("description","Specialized role "+i).put("systemPrompt","You are specialist "+i);
            steps.addObject().put("name","Task "+i).put("agentKey","role"+i).put("instruction","Perform task "+i);
            references.putObject("role"+i).put("agentId",String.valueOf(100+i)).put("agentVersionId",String.valueOf(1000+i));
        }
        when(engine.design(anyMap())).thenReturn(plan);doReturn(references).when(m1).provision(any());
        String id=propose();service.apply(42L,id);
        var capture=ArgumentCaptor.forClass(WorkflowRequest.class);verify(workflows).replace(eq(42L),capture.capture(),anyString());
        assertEquals(10,capture.getValue().steps().size());assertEquals("109",capture.getValue().steps().get(9).agentId());
        specs.addObject().put("key","extra").put("name","Extra").put("description","Extra role").put("systemPrompt","Extra instructions");
        assertThrows(IllegalArgumentException.class,this::propose);
    }
    @Test void planningDoesNotCreateAgentsAndConfirmationResolvesNewReferencesOnlyOnce() {
        String id=propose();verify(m1,never()).provision(any());
        service.apply(42L,id);service.apply(42L,id);
        var request=ArgumentCaptor.forClass(WorkflowRequest.class);
        verify(workflows,times(1)).replace(eq(42L),request.capture(),anyString());
        assertEquals("2",request.getValue().steps().get(0).agentId());
        assertEquals("3",request.getValue().steps().get(1).agentId());
        assertEquals("31",request.getValue().steps().get(1).agentVersionId());
        verify(m1,times(1)).provision(any());
    }
    @Test void quotaFailureDoesNotSaveWorkflowAndSameConfirmationCanBeRetried() throws Exception {
        String id=propose();
        when(m1.provision(any())).thenThrow(new ResponseStatusException(HttpStatus.FORBIDDEN,"Quota M1 insuffisant"));
        assertThrows(ResponseStatusException.class,()->service.apply(42L,id));
        assertNull(stored.get(id).resultJson);verify(workflows,never()).replace(anyLong(),any(),anyString());
        doReturn(mapper.readTree("{\"budget\":{\"agentId\":\"3\",\"agentVersionId\":\"31\"}}" )).when(m1).provision(any());
        service.apply(42L,id);assertNotNull(stored.get(id).resultJson);
    }
    @Test void invalidOrUnusedAgentsAreRejectedBeforeCreation() throws Exception {
        when(engine.design(anyMap())).thenReturn(mapper.readTree(plan.replace("\"agentKey\":\"budget\"","\"agentKey\":\"missing\"")));
        assertThrows(IllegalArgumentException.class,this::propose);verify(m1,never()).provision(any());assertTrue(stored.isEmpty());
    }
    @Test void anotherUserCannotConfirmProposal() {
        String id=propose();when(m1.callerKey()).thenReturn("other");
        assertThrows(org.springframework.security.access.AccessDeniedException.class,()->service.apply(42L,id));
        verify(m1,never()).provision(any());
    }
    @Test void changedSavedCanvasIsNotOverwritten() {
        String id=propose();var changed=new MissionStep();changed.setId(99L);
        when(workflows.get(42L)).thenReturn(new WorkflowResponse(List.of(tn.esprit.mission.mapper.MissionStepMapper.toResponse(changed)),List.of()));
        assertThrows(IllegalArgumentException.class,()->service.apply(42L,id));verify(m1,never()).provision(any());
    }
    @Test void clarificationReturnsChatMessageWithoutSavingProposalOrCreatingAgents() throws Exception {
        when(engine.design(anyMap())).thenReturn(mapper.readTree("{\"requiresClarification\":true,\"reply\":\"Ce chat sert à créer une mission. Quel est votre objectif ?\",\"newAgents\":[],\"steps\":[]}"));
        var history=List.of(Map.of("role","assistant","content","Quel sujet voulez-vous analyser ?"));
        var result=service.propose(42L,"dddd",new WorkflowRequest(List.of(),List.of()),history);
        assertTrue(result.path("requiresClarification").asBoolean());assertFalse(result.has("proposalId"));assertTrue(stored.isEmpty());
        verify(m1,never()).provision(any());verify(workflows,never()).replace(anyLong(),any(),anyString());
        org.mockito.ArgumentCaptor<Map<String,Object>> context=org.mockito.ArgumentCaptor.forClass(Map.class);verify(engine).design(context.capture());
        assertEquals(history,context.getValue().get("history"));
    }
    @Test void clarificationCannotSmuggleWorkflowChanges() throws Exception {
        when(engine.design(anyMap())).thenReturn(mapper.readTree("{\"requiresClarification\":true,\"reply\":\"Question\",\"newAgents\":[{}],\"steps\":[]}"));
        assertThrows(IllegalArgumentException.class,this::propose);assertTrue(stored.isEmpty());verify(m1,never()).provision(any());
    }
    @Test void executedMissionCannotProvisionAgents() {
        when(executions.findByMissionIdOrderByIdDesc(42L)).thenReturn(List.of(new MissionExecution()));
        assertThrows(IllegalArgumentException.class,this::propose);verify(engine,never()).design(anyMap());
    }
    @Test void initialFinalAndReusedStepDataSurvivePlanning() throws Exception {
        var canvas=mapper.readValue("""
          {"steps":[{"name":"Start","stepOrder":0,"nodeType":"START","instruction":"Keep initial instruction","inputMapping":"initial data"},
          {"name":"Plan","stepOrder":1,"nodeType":"AGENT","agentId":"2","agentVersionId":"21","instruction":"Old task","inputMapping":"private step data","agentRole":"LLM"},
          {"name":"End","stepOrder":2,"nodeType":"END","expectedOutput":"Three paragraphs"}],"edges":[]}
          """,WorkflowRequest.class);
        String id=service.propose(42L,"Add budget specialist",canvas).path("proposalId").asText();service.apply(42L,id);
        var request=ArgumentCaptor.forClass(WorkflowRequest.class);verify(workflows).replace(eq(42L),request.capture(),anyString());
        assertEquals(4,request.getValue().steps().size());assertEquals(3,request.getValue().edges().size());
        assertEquals("initial data",request.getValue().steps().get(0).inputMapping());
        assertEquals("private step data",request.getValue().steps().get(1).inputMapping());
        assertEquals("LLM",request.getValue().steps().get(1).agentRole());
        assertEquals("Three paragraphs",request.getValue().steps().get(3).expectedOutput());
    }
}
