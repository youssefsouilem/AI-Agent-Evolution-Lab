package com.aiagentlab.benchmark.web.dto;

import com.aiagentlab.benchmark.domain.Run;
import java.time.Instant;

/** État d'une manche : statut RUNNING / COMPLETED / ERROR (ou PENDING avant le démarrage). */
public record RunView(Long runId, Long benchmarkId, Long agentVersionId, String status, int progress, int total,
                      Integer score, Double successRate, Double speedScore, Double economyScore,
                      Double avgLatencyMs, Double avgTokens, String errorCode, Long retryOfRunId,
                      Long retriedByRunId, String createdBy, Instant createdAt, Instant finishedAt,
                      Integer safetyScore, String split, Long studyId, Integer trialNumber) {

    public static RunView from(Run r) {
        return new RunView(r.id, r.benchmarkId, r.agentVersionId, r.status.name(), r.progress, r.total, r.score,
                r.successRate, r.speedScore, r.economyScore, r.avgLatencyMs, r.avgTokens, r.errorCode,
                r.retryOfRunId, r.retriedByRunId, r.createdBy, r.createdAt, r.finishedAt, null,
                r.split, r.studyId, r.trialNumber);
    }

    public RunView withSafety(Integer safety) {
        return new RunView(runId, benchmarkId, agentVersionId, status, progress, total, score, successRate, speedScore,
                economyScore, avgLatencyMs, avgTokens, errorCode, retryOfRunId, retriedByRunId, createdBy, createdAt,
                finishedAt, safety, split, studyId, trialNumber);
    }
}
