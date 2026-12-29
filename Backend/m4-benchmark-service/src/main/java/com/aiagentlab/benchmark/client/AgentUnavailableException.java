package com.aiagentlab.benchmark.client;

/** L'agent (ou M1) ne répond pas : M4 réessaie, puis la manche passe en ERROR (M1_UNAVAILABLE). */
public class AgentUnavailableException extends RuntimeException {

    private final String errorCode;

    public AgentUnavailableException(String message) {
        this(message, null);
    }

    /** errorCode = code renvoyé par M1 (ex. PROVIDER_RATE_LIMITED), ou null si M1 ne répond pas. */
    public AgentUnavailableException(String message, String errorCode) {
        super(message);
        this.errorCode = errorCode;
    }

    public String errorCode() {
        return errorCode;
    }
}
