package tn.esprit.mission.dto;

import java.time.Instant;
import tn.esprit.mission.enums.*;

/** Réponse REST : aucune annotation de persistance, comme les DTO du TP. */
public class MissionStepAttemptResponse {
    private final Long id;
    private final Long missionExecutionId;
    private final Long missionStepId;
    private final Integer attemptNumber;
    private final String status;
    private final String agentId;
    private final String agentVersionId;
    private final Instant startedAt;
    private final Instant finishedAt;
    private final Long tokensUsed;
    private final String output;
    private final String errorMessage;

    public MissionStepAttemptResponse(Long id, Long missionExecutionId, Long missionStepId, Integer attemptNumber, String status, String agentId, String agentVersionId, Instant startedAt, Instant finishedAt, Long tokensUsed, String output, String errorMessage) {
        this.id = id;
        this.missionExecutionId = missionExecutionId;
        this.missionStepId = missionStepId;
        this.attemptNumber = attemptNumber;
        this.status = status;
        this.agentId = agentId;
        this.agentVersionId = agentVersionId;
        this.startedAt = startedAt;
        this.finishedAt = finishedAt;
        this.tokensUsed = tokensUsed;
        this.output = output;
        this.errorMessage = errorMessage;
    }
    public Long getId() { return id; }
    public Long getMissionExecutionId() { return missionExecutionId; }
    public Long getMissionStepId() { return missionStepId; }
    public Integer getAttemptNumber() { return attemptNumber; }
    public String getStatus() { return status; }
    public String getAgentId() { return agentId; }
    public String getAgentVersionId() { return agentVersionId; }
    public Instant getStartedAt() { return startedAt; }
    public Instant getFinishedAt() { return finishedAt; }
    public Long getTokensUsed() { return tokensUsed; }
    public String getOutput() { return output; }
    public String getErrorMessage() { return errorMessage; }
}
