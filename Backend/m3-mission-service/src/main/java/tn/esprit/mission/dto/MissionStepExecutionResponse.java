package tn.esprit.mission.dto;

import java.time.Instant;
import tn.esprit.mission.enums.*;

/** Réponse REST : aucune annotation de persistance, comme les DTO du TP. */
public class MissionStepExecutionResponse {
    private final Long id;
    private final Long missionExecutionId;
    private final Long missionStepId;
    private final ExecutionStatus status;
    private final Instant startedAt;
    private final Instant finishedAt;
    private final String output;
    private final String errorMessage;
    private final Long tokensUsed;
    private final Integer attemptNumber;

    public MissionStepExecutionResponse(Long id, Long missionExecutionId, Long missionStepId, ExecutionStatus status, Instant startedAt, Instant finishedAt, String output, String errorMessage, Long tokensUsed, Integer attemptNumber) {
        this.id = id;
        this.missionExecutionId = missionExecutionId;
        this.missionStepId = missionStepId;
        this.status = status;
        this.startedAt = startedAt;
        this.finishedAt = finishedAt;
        this.output = output;
        this.errorMessage = errorMessage;
        this.tokensUsed = tokensUsed;
        this.attemptNumber = attemptNumber;
    }
    public Long getId() { return id; }
    public Long getMissionExecutionId() { return missionExecutionId; }
    public Long getMissionStepId() { return missionStepId; }
    public ExecutionStatus getStatus() { return status; }
    public Instant getStartedAt() { return startedAt; }
    public Instant getFinishedAt() { return finishedAt; }
    public String getOutput() { return output; }
    public String getErrorMessage() { return errorMessage; }
    public Long getTokensUsed() { return tokensUsed; }
    public Integer getAttemptNumber() { return attemptNumber; }
}
