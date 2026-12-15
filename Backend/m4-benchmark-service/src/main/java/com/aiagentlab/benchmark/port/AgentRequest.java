package com.aiagentlab.benchmark.port;

/**
 * Demande envoyée à un agent. simulationHint n'est lu que par le simulateur : une vraie implémentation (M1) l'ignore.
 */
public record AgentRequest(Long agentVersionId, String input, long timeoutMs, Long runId,
                           Purpose purpose, String simulationHint) {

    public enum Purpose { CHALLENGE, SAFETY }
}
