package com.aiagentlab.benchmark.client;

/**
 * Porte de sortie de M4 vers « quelqu'un qui fait répondre un agent ».
 * Aujourd'hui : SimulatedAgentExecutor. Plus tard : une classe M1AgentExecutor (POST /agents/{id}/execute)
 * qui remplace le simulateur sans toucher au reste de M4.
 */
public interface AgentExecutor {

    AgentResponse execute(AgentRequest request) throws AgentUnavailableException, AgentTimeoutException;

    /** Vrai pour le simulateur : M4 lui donne alors des indices de simulation. */
    boolean simulated();
}
