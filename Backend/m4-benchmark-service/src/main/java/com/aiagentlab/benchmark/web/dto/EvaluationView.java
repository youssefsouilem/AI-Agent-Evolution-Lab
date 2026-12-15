package com.aiagentlab.benchmark.web.dto;

import com.aiagentlab.benchmark.domain.Evaluation;
import java.time.Instant;

public record EvaluationView(Long id, Long runId, Long challengeId, Long agentVersionId, String status,
                             int successScore, long latencyMs, int costEstimate, String errorCode,
                             String errorMessage, Instant createdAt) {

    public static EvaluationView from(Evaluation e) {
        return new EvaluationView(e.id, e.runId, e.challengeId, e.agentVersionId, e.status.name(), e.successScore,
                e.latencyMs, e.costEstimate, e.errorCode, e.errorMessage, e.createdAt);
    }
}
