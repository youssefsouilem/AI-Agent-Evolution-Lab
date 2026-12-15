package tn.esprit.mission.dto;

// Une mesure par étape d'agent, jamais les totaux d'une mission attribués à un agent.
public record M6CheckRequest(Long executionId, Long agentId, Long agentVersionId,
    long durationMs, int tokensUsed, int retryCount, String executionStatus, Long modelVersionId) {}
