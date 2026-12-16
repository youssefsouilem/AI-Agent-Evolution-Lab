package com.aiagentlab.benchmark.web.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.NotNull;
import java.util.Map;

/**
 * Corps de POST /api/benchmarks/runs.
 * Deux formats acceptés : celui de M4 {benchmarkId, agentVersionId} et celui de M5
 * {benchmarkId, agentId, baseVersionId, params, split, studyId, trialNumber}.
 * Les champs propres à M5 (agentId, params, split, studyId, trialNumber) sont acceptés mais pas encore utilisés.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record StartRunRequest(@NotNull Long benchmarkId, Long agentVersionId, Long baseVersionId, Long agentId,
                              Map<String, Object> params, String split, Long studyId, Integer trialNumber) {

    /** La version à tester : agentVersionId (M4) sinon baseVersionId (M5). */
    @JsonIgnore
    public Long resolvedVersionId() {
        return agentVersionId != null ? agentVersionId : baseVersionId;
    }
}
