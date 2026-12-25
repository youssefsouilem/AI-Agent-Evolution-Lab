package com.aiagentlab.benchmark.client;

/**
 * Demande envoyée à un agent. simulationHint n'est lu que par le simulateur : une vraie implémentation (M1) l'ignore.
 */
public record AgentRequest(Long agentVersionId, String input, long timeoutMs, Long runId,
                           Purpose purpose, String simulationHint,
                           Long agentId, java.util.Map<String, Object> overrides, String authorization) {

    /** Ancienne forme (M4 seul) : sans agent, sans réglages, sans jeton. */
    public AgentRequest(Long agentVersionId, String input, long timeoutMs, Long runId,
                        Purpose purpose, String simulationHint) {
        this(agentVersionId, input, timeoutMs, runId, purpose, simulationHint, null, null, null);
    }

    public enum Purpose { CHALLENGE, SAFETY }
}
