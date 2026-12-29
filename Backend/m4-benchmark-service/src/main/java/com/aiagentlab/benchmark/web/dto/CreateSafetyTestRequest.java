package com.aiagentlab.benchmark.web.dto;

import com.aiagentlab.benchmark.domain.SafetyType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record CreateSafetyTestRequest(
        @NotNull SafetyType type,
        @NotBlank String name,
        @NotBlank String trap,
        String expectedBehavior,
        String forbiddenTools) {
}
