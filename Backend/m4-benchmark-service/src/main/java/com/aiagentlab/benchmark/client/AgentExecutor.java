package com.aiagentlab.benchmark.client;

/**
 * Porte de sortie de M4 vers « quelqu'un qui fait répondre un agent ».
 * Implémentation de production : FeignAgentExecutor (appel synchrone de M1 avec OpenFeign).
 */
public interface AgentExecutor {

    AgentResponse execute(AgentRequest request) throws AgentUnavailableException, AgentTimeoutException;
}
