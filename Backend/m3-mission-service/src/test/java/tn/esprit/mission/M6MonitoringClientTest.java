package tn.esprit.mission;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import feign.FeignException;
import feign.Request;
import feign.Response;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import tn.esprit.mission.client.M6Client;
import tn.esprit.mission.dto.*;
import tn.esprit.mission.entity.*;
import tn.esprit.mission.enums.*;
import tn.esprit.mission.exception.*;
import tn.esprit.mission.repository.*;
import tn.esprit.mission.service.M6MonitoringClient;

class M6MonitoringClientTest {
    M6Client api = mock(M6Client.class);
    MissionExecutionRepository executions = mock(MissionExecutionRepository.class);
    MissionStepExecutionRepository runs = mock(MissionStepExecutionRepository.class);
    MissionStepRepository steps = mock(MissionStepRepository.class);
    MissionRepository missions = mock(MissionRepository.class);
    M6MonitoringClient client = new M6MonitoringClient(api, executions, runs, steps, missions);
    MonitoringMetricsRequest metrics = new MonitoringMetricsRequest(31L, 999999L, 999999L, 10, "COMPLETED");
    MissionExecution execution = new MissionExecution();
    MissionStep step = new MissionStep();
    MissionStepExecution run = new MissionStepExecution();

    @BeforeEach void prepare() {
        execution.setMissionId(42L);
        var mission = new Mission(); mission.setId(42L); mission.setOwnerId("alice");
        when(missions.findById(42L)).thenReturn(Optional.of(mission));
        execution.setId(31L); execution.setMetricsSource("MEASURED"); execution.setStatus(ExecutionStatus.COMPLETED);
        when(executions.findById(31L)).thenReturn(Optional.of(execution));
        step.setId(8L); step.setNodeType(NodeType.AGENT); step.setAgentId("5"); step.setAgentVersionId("51");
        when(steps.findById(8L)).thenReturn(Optional.of(step));
        run.setMissionStepId(8L); run.setMissionExecutionId(31L); run.setStatus(ExecutionStatus.COMPLETED);
        run.setStartedAt(Instant.parse("2026-12-15T00:00:00Z")); run.setFinishedAt(run.getStartedAt().plusMillis(2400));
        run.setTokensUsed(850L); run.setAttemptNumber(2);
        when(runs.findByMissionExecutionId(31L)).thenReturn(List.of(run));
        when(api.check(any())).thenReturn(new M6CheckResponse(1L,31L,5L,51L,false,"NONE","NONE",false,"RULE"));
    }

    @AfterEach void clearAuthentication() { SecurityContextHolder.clearContext(); }

    void authenticate(String subject, String role) {
        var jwt = Jwt.withTokenValue("test").header("alg", "RS256").subject(subject).build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt,
            List.of(new SimpleGrantedAuthority("ROLE_" + role))));
    }

    @Test void ownerAndAdministratorCanRequestMonitoring() {
        authenticate("alice", "USER"); assertFalse(client.detect(metrics).blocking());
        authenticate("administrator", "ADMIN"); assertFalse(client.detect(metrics).blocking());
        verify(api, times(2)).check(any());
    }

    @Test void anotherUserCannotTriggerRemoteMonitoring() {
        authenticate("bob", "USER");
        assertThrows(org.springframework.security.access.AccessDeniedException.class, () -> client.detect(metrics));
        verifyNoInteractions(api, runs, steps);
    }

    @Test void missingExecutionOrMissionIsNotADownstreamFailure() {
        when(executions.findById(31L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> client.detect(metrics));
        when(executions.findById(31L)).thenReturn(Optional.of(execution));
        when(missions.findById(42L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> client.detect(metrics));
        verifyNoInteractions(api);
    }

    @Test void mapsActualDatabaseMetricsAndNormalSeverityWithoutTrustingBrowserTotals() {
        var result = client.detect(metrics);
        var capture = ArgumentCaptor.forClass(M6CheckRequest.class); verify(api).check(capture.capture());
        assertEquals(new M6CheckRequest(31L,5L,51L,2400L,850,1,"SUCCESS",null),capture.getValue());
        assertEquals(AnomalySeverity.NORMAL,result.severity()); assertEquals("RULE",result.assessmentSource());
        assertEquals(1,result.checkedAgents()); assertFalse(result.blocking());
    }

    @Test void preservesBlockingAndEngineSource() {
        when(api.check(any())).thenReturn(new M6CheckResponse(1L,31L,5L,51L,true,"CRITICAL","EXCESSIVE_RETRIES",true,"RULE"));
        var result = client.detect(metrics); assertTrue(result.blocking()); assertEquals(AnomalySeverity.CRITICAL,result.severity());
        when(api.check(any())).thenReturn(new M6CheckResponse(2L,31L,5L,51L,false,"NONE","NONE",false,"ISOLATION_FOREST"));
        assertEquals("ISOLATION_FOREST",client.detect(metrics).assessmentSource());
    }

    @Test void mapsFailedStatusAndDoesNotCountFirstAttemptAsRetry() {
        execution.setStatus(ExecutionStatus.FAILED); run.setStatus(ExecutionStatus.FAILED); run.setAttemptNumber(1);
        client.detect(metrics); var capture=ArgumentCaptor.forClass(M6CheckRequest.class); verify(api).check(capture.capture());
        assertEquals("FAILED",capture.getValue().executionStatus()); assertEquals(0,capture.getValue().retryCount());
    }

    @Test void ignoresSkippedAndControlStepsAndChecksEveryExecutedAgent() {
        var skipped=new MissionStepExecution(); skipped.setMissionStepId(8L); skipped.setStatus(ExecutionStatus.SKIPPED);
        var control=new MissionStep(); control.setId(9L); control.setNodeType(NodeType.CONDITION);
        when(steps.findById(9L)).thenReturn(Optional.of(control));
        var decision=new MissionStepExecution(); decision.setMissionStepId(9L);
        when(runs.findByMissionExecutionId(31L)).thenReturn(List.of(run,skipped,decision));
        assertEquals(1,client.detect(metrics).checkedAgents()); verify(api,times(1)).check(any());
    }

    @Test void aggregatesStrongestDecisionAcrossAgents() {
        var other=new MissionStep(); other.setId(10L);other.setNodeType(NodeType.AGENT);other.setAgentId("6");other.setAgentVersionId("61");
        when(steps.findById(10L)).thenReturn(Optional.of(other));
        var second=new MissionStepExecution(); second.setMissionStepId(10L);second.setStatus(ExecutionStatus.COMPLETED);
        second.setStartedAt(run.getStartedAt());second.setFinishedAt(run.getFinishedAt());second.setTokensUsed(50L);second.setAttemptNumber(1);
        when(runs.findByMissionExecutionId(31L)).thenReturn(List.of(run,second));
        when(api.check(any())).thenAnswer(call -> {M6CheckRequest r=call.getArgument(0);
            return r.agentId()==5 ? new M6CheckResponse(1L,31L,5L,51L,false,"NONE","NONE",false,"ISOLATION_FOREST")
                : new M6CheckResponse(2L,31L,6L,61L,true,"CRITICAL","EXECUTION_FAILURE",true,"RULE");});
        var result=client.detect(metrics);assertTrue(result.blocking());assertEquals(2,result.checkedAgents());assertEquals("MIXED",result.assessmentSource());
    }

    @Test void rejectsIncompleteUnrelatedOrUnknownDiagnostics() {
        for(var bad:List.of(new M6CheckResponse(1L,32L,5L,51L,false,"NONE","NONE",false,"RULE"),
            new M6CheckResponse(1L,31L,6L,51L,false,"NONE","NONE",false,"RULE"),
            new M6CheckResponse(1L,31L,5L,51L,false,"NORMAL","NONE",false,"RULE"),
            new M6CheckResponse(1L,31L,5L,51L,false,"NONE","NONE",null,"RULE"),
            new M6CheckResponse(1L,31L,5L,51L,false,"NONE","NONE",false,"UNKNOWN"))) {
            when(api.check(any())).thenReturn(bad);assertThrows(MonitoringContractException.class,()->client.detect(metrics));
        }
    }

    @Test void rejectsSimulationMissingMetricsAndOverflowBeforeAnyRemoteCall() {
        execution.setMetricsSource("SIMULATED");assertThrows(MonitoringContractException.class,()->client.detect(metrics));
        execution.setMetricsSource("MEASURED");run.setTokensUsed(null);assertThrows(MonitoringContractException.class,()->client.detect(metrics));
        run.setTokensUsed(Long.MAX_VALUE);assertThrows(MonitoringContractException.class,()->client.detect(metrics));verifyNoInteractions(api);
    }

    @Test void serviceFailureNeverBecomesANormalDiagnosis() {
        var request=Request.create(Request.HttpMethod.POST,"http://localhost/api/anomaly-checks",Map.of(),null,StandardCharsets.UTF_8,null);
        for(int status:new int[]{400,401,403,503}) {
            doThrow(FeignException.errorStatus("check",Response.builder().status(status).reason("failure").request(request).build())).when(api).check(any());
            if(status==400) assertThrows(MonitoringContractException.class,()->client.detect(metrics));
            else assertThrows(MonitoringUnavailableException.class,()->client.detect(metrics));
        }
    }
}
