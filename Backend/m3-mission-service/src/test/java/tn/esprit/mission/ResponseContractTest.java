package tn.esprit.mission;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import tn.esprit.mission.entity.*;
import tn.esprit.mission.mapper.*;
import tn.esprit.mission.enums.*;

import static org.junit.jupiter.api.Assertions.*;

/** Le changement de couches ne doit pas changer le contrat JSON du frontend. */
class ResponseContractTest {
    private final ObjectMapper json = new ObjectMapper().findAndRegisterModules();

    @Test
    void missionResponsePreservesTheExistingJsonWithoutReturningAJpaEntity() {
        var mission = new Mission();
        mission.setId(83L);
        mission.setName("Mission réelle");
        mission.setObjective("Calculer une somme et vérifier le résultat.");
        mission.setWorkflowObjective(mission.getObjective());
        mission.setSelectionMode(SelectionMode.MANUAL);
        mission.setMaxAttempts(2);
        mission.setOwnerId("user-1");
        mission.setCreatedAt(Instant.parse("2026-12-27T10:00:00Z"));
        mission.setUpdatedAt(mission.getCreatedAt());
        assertSameJson(mission, MissionMapper.toResponse(mission));
    }

    @Test
    void executionAndWorkflowResponsesKeepIdsMetricsAndResults() {
        var execution = new MissionExecution();
        execution.setId(28L);
        execution.setMissionId(83L);
        execution.setStatus(ExecutionStatus.COMPLETED);
        execution.setFinalResult("Résultat validé");
        execution.setTotalTokensUsed(308L);
        execution.setPublicationStatus("APPROVED");
        assertSameJson(execution, MissionExecutionMapper.toResponse(execution));
        var step = new MissionStep();
        step.setId(7L); step.setMissionId(83L); step.setAgentId("630");
        step.setAgentVersionId("512"); step.setNodeType(NodeType.AGENT);
        step.setName("Calcul"); step.setStepOrder(0); step.setPositionX(120.0);
        assertSameJson(step, MissionStepMapper.toResponse(step));
        var edge = new WorkflowEdge();
        edge.setId(9L); edge.setSourceStepId(7L); edge.setTargetStepId(8L); edge.setCorrection(true);
        assertSameJson(edge, WorkflowEdgeMapper.toResponse(edge));
        var attempt = new MissionStepAttempt();
        attempt.id = 4L; attempt.missionExecutionId = 28L; attempt.tokensUsed = 308L;
        assertSameJson(attempt, MissionStepAttemptMapper.toResponse(attempt));
        assertSameJson(new MissionStepExecution(), MissionStepExecutionMapper.toResponse(new MissionStepExecution()));
    }

    private void assertSameJson(Object entity, Object response) {
        assertEquals(json.valueToTree(entity), json.valueToTree(response));
        assertFalse(response.getClass().isAnnotationPresent(jakarta.persistence.Entity.class));
    }
}
