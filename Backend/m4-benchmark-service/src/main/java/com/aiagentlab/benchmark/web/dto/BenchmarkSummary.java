package com.aiagentlab.benchmark.web.dto;

import com.aiagentlab.benchmark.domain.Benchmark;
import java.time.Instant;

/** Ligne de la liste « Mes benchmarks ». */
public record BenchmarkSummary(Long id, String name, String description, String kind, String status, int version,
                               int challengeCount, Instant createdAt) {

    public static BenchmarkSummary from(Benchmark b) {
        return new BenchmarkSummary(b.id, b.name, b.description, b.kind.name(), b.status.name(), b.version,
                b.challenges.size(), b.createdAt);
    }
}
