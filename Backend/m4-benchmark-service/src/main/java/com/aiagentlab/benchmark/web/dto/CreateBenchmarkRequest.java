package com.aiagentlab.benchmark.web.dto;

import com.aiagentlab.benchmark.domain.BenchmarkKind;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

/** Les poids sont facultatifs (70 / 20 / 10 par défaut) mais doivent faire 100 au total. */
public record CreateBenchmarkRequest(
        @NotBlank String name,
        String description,
        BenchmarkKind kind,
        @Min(0) @Max(100) Integer weightSuccess,
        @Min(0) @Max(100) Integer weightLatency,
        @Min(0) @Max(100) Integer weightCost) {
}
