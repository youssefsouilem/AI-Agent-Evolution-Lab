package tn.esprit.mission.dto;

import java.time.Instant;
import tn.esprit.mission.enums.*;

/** Réponse REST : aucune annotation de persistance, comme les DTO du TP. */
public class MissionExecutionResponse {
    private final String monitoringDiagnostic;
    private final String monitoringError;
    private final String orchestratorRequest;
    private final String orchestratorState;
    private final String candidateResult;
    private final String metricsSource;
    private final String publicationStatus;
    private final Long id;
    private final Long missionId;
    private final ExecutionStatus status;
    private final Instant startedAt;
    private final Instant requestedAt;
    private final Instant finishedAt;
    private final String finalResult;
    private final Long totalTokensUsed;
    private final String errorMessage;
    private final Integer attemptsUsed;

    public MissionExecutionResponse(String monitoringDiagnostic, String monitoringError, String orchestratorRequest, String orchestratorState, String candidateResult, String metricsSource, String publicationStatus, Long id, Long missionId, ExecutionStatus status, Instant startedAt, Instant requestedAt, Instant finishedAt, String finalResult, Long totalTokensUsed, String errorMessage, Integer attemptsUsed) {
        this.monitoringDiagnostic = monitoringDiagnostic;
        this.monitoringError = monitoringError;
        this.orchestratorRequest = orchestratorRequest;
        this.orchestratorState = orchestratorState;
        this.candidateResult = candidateResult;
        this.metricsSource = metricsSource;
        this.publicationStatus = publicationStatus;
        this.id = id;
        this.missionId = missionId;
        this.status = status;
        this.startedAt = startedAt;
        this.requestedAt = requestedAt;
        this.finishedAt = finishedAt;
        this.finalResult = finalResult;
        this.totalTokensUsed = totalTokensUsed;
        this.errorMessage = errorMessage;
        this.attemptsUsed = attemptsUsed;
    }
    public String getMonitoringDiagnostic() { return monitoringDiagnostic; }
    public String getMonitoringError() { return monitoringError; }
    public String getOrchestratorRequest() { return orchestratorRequest; }
    public String getOrchestratorState() { return orchestratorState; }
    public String getCandidateResult() { return candidateResult; }
    public String getMetricsSource() { return metricsSource; }
    public String getPublicationStatus() { return publicationStatus; }
    public Long getId() { return id; }
    public Long getMissionId() { return missionId; }
    public ExecutionStatus getStatus() { return status; }
    public Instant getStartedAt() { return startedAt; }
    public Instant getRequestedAt() { return requestedAt; }
    public Instant getFinishedAt() { return finishedAt; }
    public String getFinalResult() { return finalResult; }
    public Long getTotalTokensUsed() { return totalTokensUsed; }
    public String getErrorMessage() { return errorMessage; }
    public Integer getAttemptsUsed() { return attemptsUsed; }
}
