package com.aiagentlab.benchmark.web.dto;

import com.aiagentlab.benchmark.domain.ScoringType;
import com.aiagentlab.benchmark.domain.Split;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

public record CreateChallengeRequest(
        String code,
        @NotBlank String title,
        String prompt,
        ScoringType scoringType,
        @NotBlank String expectedKeywords,
        Split split,
        @Min(1000) Long timeoutMs) {
}
