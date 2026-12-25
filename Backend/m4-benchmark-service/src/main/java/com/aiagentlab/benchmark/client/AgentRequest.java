package com.aiagentlab.benchmark.client;

/**
 * Demande envoyée à un agent réel de M1.
 */
public record AgentRequest(Long agentVersionId, String input, long timeoutMs, Long runId,
                           Purpose purpose,
                           Long agentId, java.util.Map<String, Object> overrides, String authorization) {

    /** Ancienne forme (M4 seul) : sans agent, sans réglages, sans jeton. */
    public AgentRequest(Long agentVersionId, String input, long timeoutMs, Long runId,
                        Purpose purpose) {
        this(agentVersionId, input, timeoutMs, runId, purpose, null, null, null);
    }

    public enum Purpose { CHALLENGE, SAFETY }
}
