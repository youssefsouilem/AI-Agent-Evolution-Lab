package com.aiagentlab.benchmark.client;

/** L'agent (ou M1) ne répond pas : M4 réessaie, puis la manche passe en ERROR (M1_UNAVAILABLE). */
public class AgentUnavailableException extends RuntimeException {
    public AgentUnavailableException(String message) {
        super(message);
    }
}
