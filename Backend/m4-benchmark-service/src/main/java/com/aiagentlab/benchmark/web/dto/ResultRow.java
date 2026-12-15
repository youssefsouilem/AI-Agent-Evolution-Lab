package com.aiagentlab.benchmark.web.dto;

/** Une ligne du classement : la dernière manche terminée d'une version d'agent. */
public record ResultRow(Long agentVersionId, int score, double successRate, double speedScore, double economyScore,
                        double avgLatencyMs, double avgTokens, Integer safetyScore, int completedRuns,
                        Long lastRunId) {
}
