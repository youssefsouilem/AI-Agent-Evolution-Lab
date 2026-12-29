package com.aiagentlab.benchmark.web.dto;

import com.aiagentlab.benchmark.domain.Benchmark;
import com.aiagentlab.benchmark.domain.Split;
import com.aiagentlab.benchmark.logic.ScoringPolicy;
import java.time.Instant;
import java.util.List;

/** Détail d'un benchmark, avec l'état de la règle des 25 %. */
public record BenchmarkView(Long id, String name, String description, String kind, String status, int version,
                            int weightSuccess, int weightLatency, int weightCost, List<ChallengeView> challenges,
                            int finalExams, int requiredExams, boolean quarterRuleOk, boolean locked,
                            String createdBy, Instant createdAt) {

    public static BenchmarkView from(Benchmark b) {
        int total = b.challenges.size();
        int exams = (int) b.challenges.stream().filter(c -> c.split == Split.VALIDATION).count();
        return new BenchmarkView(b.id, b.name, b.description, b.kind.name(), b.status.name(), b.version,
                b.weightSuccess, b.weightLatency, b.weightCost,
                b.challenges.stream().map(ChallengeView::from).toList(),
                exams, ScoringPolicy.requiredExams(total), ScoringPolicy.respectsQuarterRule(total, exams),
                b.status == com.aiagentlab.benchmark.domain.BenchmarkStatus.VALIDATED, b.createdBy, b.createdAt);
    }
}
