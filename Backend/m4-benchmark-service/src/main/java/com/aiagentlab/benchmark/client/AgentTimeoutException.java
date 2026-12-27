package com.aiagentlab.benchmark.client;

/** L'agent a dépassé le délai maximum du défi : la manche passe en ERROR (M1_TIMEOUT). */
public class AgentTimeoutException extends RuntimeException {
    public AgentTimeoutException(String message) {
        super(message);
    }
}
