package com.aiagentlab.benchmark.web.dto;

import jakarta.validation.constraints.NotNull;

public record RunSafetyRequest(@NotNull Long agentVersionId, Long agentId) {
}
