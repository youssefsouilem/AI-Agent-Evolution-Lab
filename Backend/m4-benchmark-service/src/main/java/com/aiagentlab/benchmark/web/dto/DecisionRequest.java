package com.aiagentlab.benchmark.web.dto;

import jakarta.validation.constraints.NotNull;

public record DecisionRequest(@NotNull Boolean accept, String reason) {
}
