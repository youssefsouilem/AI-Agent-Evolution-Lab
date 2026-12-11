package com.aiagentlab.benchmark.web.dto;

import jakarta.validation.constraints.NotNull;

public record StartRunRequest(@NotNull Long benchmarkId, @NotNull Long agentVersionId) {
}
