package tn.esprit.mission.service;

import feign.FeignException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Objects;
import org.springframework.stereotype.Component;
import tn.esprit.mission.client.M6Client;
import tn.esprit.mission.dto.*;
import tn.esprit.mission.entity.MissionStepExecution;
import tn.esprit.mission.enums.AnomalySeverity;
import tn.esprit.mission.enums.ExecutionStatus;
import tn.esprit.mission.enums.NodeType;
import tn.esprit.mission.exception.MonitoringContractException;
import tn.esprit.mission.exception.MonitoringUnavailableException;
import tn.esprit.mission.exception.ResourceNotFoundException;
import tn.esprit.mission.repository.*;

@Component
public class M6MonitoringClient {
    private final M6Client client;
    private final MissionExecutionRepository executions;
    private final MissionStepExecutionRepository stepExecutions;
    private final MissionStepRepository steps;
    private final MissionRepository missions;

    public M6MonitoringClient(M6Client client, MissionExecutionRepository executions,
        MissionStepExecutionRepository stepExecutions, MissionStepRepository steps, MissionRepository missions) {
        this.client = client;
        this.executions = executions;
        this.stepExecutions = stepExecutions;
        this.steps = steps;
        this.missions = missions;
    }

    public M6DiagnosticResponse detect(MonitoringMetricsRequest metrics) {
        var execution = executions.findById(metrics.executionId()).orElseThrow(() ->
            new ResourceNotFoundException("Exécution M3 introuvable pour le contrôle M6."));
        // Le contrôle externe respecte les mêmes droits que la lecture de la mission.
        var mission = missions.findById(execution.getMissionId()).orElseThrow(() ->
            new ResourceNotFoundException("Mission M3 introuvable pour le contrôle M6."));
        MissionAccess.check(mission);
        if (!"MEASURED".equals(execution.getMetricsSource()) ||
            execution.getStatus() != ExecutionStatus.COMPLETED && execution.getStatus() != ExecutionStatus.FAILED) {
            throw new MonitoringContractException("M6 nécessite une exécution réelle terminée ou échouée.");
        }
        // Les métriques du navigateur ne servent jamais de source de vérité.
        var requests = new ArrayList<M6CheckRequest>();
        for (var run : stepExecutions.findByMissionExecutionId(execution.getId())) {
            var step = steps.findById(run.getMissionStepId()).orElseThrow(() ->
                new MonitoringContractException("Étape de mission introuvable."));
            if (step.getNodeType() != NodeType.AGENT || run.getStatus() == ExecutionStatus.SKIPPED
                || run.getStatus() == ExecutionStatus.CANCELLED) continue;
            requests.add(request(execution.getId(), step.getAgentId(), step.getAgentVersionId(), run));
        }
        if (requests.isEmpty()) throw new MonitoringContractException("Aucune étape d'agent mesurée à contrôler.");
        boolean detected = false, blocking = false;
        AnomalySeverity severity = AnomalySeverity.NORMAL;
        var reasons = new ArrayList<String>();
        var sources = new HashSet<String>();
        for (var request : requests) {
            M6CheckResponse response;
            try {
                response = client.check(request);
            } catch (FeignException exception) {
                if (exception.status() == 401 || exception.status() == 403) {
                    throw new MonitoringUnavailableException("M6 a refusé l'authentification. Vérifiez le jeton, l'audience et les rôles Keycloak. Le résultat reste en attente de contrôle.", null);
                }
                if (exception.status() >= 400 && exception.status() < 500) {
                    throw new MonitoringContractException("M6 a refusé le contrôle (HTTP " + exception.status() + ").", exception);
                }
                throw new MonitoringUnavailableException("M6 ne répond pas. Le résultat reste en attente de contrôle.", exception);
            }
            if (response == null || response.id() == null ||
                !Objects.equals(request.executionId(), response.executionId()) ||
                !Objects.equals(request.agentId(), response.agentId()) ||
                !Objects.equals(request.agentVersionId(), response.agentVersionId()) ||
                response.anomalyDetected() == null || response.blocking() == null ||
                !java.util.Set.of("RULE", "ISOLATION_FOREST").contains(Objects.toString(response.source(), ""))) {
                throw new MonitoringContractException("Diagnostic M6 incomplet ou associé à une autre étape.");
            }
            AnomalySeverity current = switch (Objects.toString(response.severity(), "")) {
                case "NONE" -> AnomalySeverity.NORMAL;
                case "MINOR" -> AnomalySeverity.MINOR;
                case "CRITICAL" -> AnomalySeverity.CRITICAL;
                default -> throw new MonitoringContractException("Gravité M6 inconnue.");
            };
            if (Boolean.TRUE.equals(response.blocking()) && !Boolean.TRUE.equals(response.anomalyDetected()) ||
                current != AnomalySeverity.NORMAL && !Boolean.TRUE.equals(response.anomalyDetected()))
                throw new MonitoringContractException("Diagnostic M6 incohérent.");
            if (current.ordinal() > severity.ordinal()) severity = current;
            detected |= response.anomalyDetected();
            blocking |= response.blocking();
            sources.add(response.source());
            if (response.anomalyDetected()) reasons.add("Agent " + request.agentId() + " : " + response.reason());
        }
        return new M6DiagnosticResponse(detected, severity, reasons.isEmpty() ? "NONE" : String.join(" ; ", reasons),
            blocking, sources.size() == 1 ? sources.iterator().next() : "MIXED", requests.size());
    }

    private static M6CheckRequest request(Long executionId, String agent, String version, MissionStepExecution run) {
        if (run.getStatus() != ExecutionStatus.COMPLETED && run.getStatus() != ExecutionStatus.FAILED ||
            run.getStartedAt() == null || run.getFinishedAt() == null || run.getTokensUsed() == null ||
            run.getTokensUsed() < 0 || run.getAttemptNumber() == null || run.getAttemptNumber() < 1) {
            throw new MonitoringContractException("Métriques mesurées de l'étape incomplètes.");
        }
        try {
            long duration = Duration.between(run.getStartedAt(), run.getFinishedAt()).toMillis();
            long agentId = Long.parseLong(agent), versionId = Long.parseLong(version);
            if (duration < 0 || agentId < 1 || versionId < 1) throw new IllegalArgumentException();
            return new M6CheckRequest(executionId, agentId, versionId, duration, Math.toIntExact(run.getTokensUsed()),
                run.getAttemptNumber() - 1, run.getStatus() == ExecutionStatus.COMPLETED ? "SUCCESS" : "FAILED", null);
        } catch (RuntimeException invalid) {
            throw new MonitoringContractException("Identifiants ou métriques de l'étape invalides pour M6.", invalid);
        }
    }

    public static void validate(M6DiagnosticResponse diagnostic) {
        if (diagnostic == null || diagnostic.anomalyDetected() == null || diagnostic.severity() == null || diagnostic.blocking() == null)
            throw new MonitoringContractException("Diagnostic M6 incomplet : anomalyDetected, severity et blocking sont obligatoires.");
    }
}
