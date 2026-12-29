package com.aiagentlab.benchmark.service;

import com.aiagentlab.benchmark.domain.Run;
import com.aiagentlab.benchmark.domain.RunStatus;
import com.aiagentlab.benchmark.repository.BenchmarkRepository;
import com.aiagentlab.benchmark.repository.RunRepository;
import com.aiagentlab.benchmark.web.ApiException;
import com.aiagentlab.benchmark.web.dto.CompareView;
import com.aiagentlab.benchmark.web.dto.Criterion;
import com.aiagentlab.benchmark.web.dto.ResultRow;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Classement des versions TESTÉES d'un benchmark (au moins une manche terminée) et duel entre deux versions. */
@Service
public class ResultService {

    private final RunRepository runs;
    private final BenchmarkRepository benchmarks;
    private final SafetyService safety;

    public ResultService(RunRepository runs, BenchmarkRepository benchmarks, SafetyService safety) {
        this.runs = runs;
        this.benchmarks = benchmarks;
        this.safety = safety;
    }

    @Transactional(readOnly = true)
    public List<ResultRow> ranking(Long benchmarkId) {
        if (!benchmarks.existsById(benchmarkId)) {
            throw ApiException.notFound("BENCHMARK_NOT_FOUND", "Benchmark introuvable : " + benchmarkId);
        }
        // Les manches arrivent de la plus récente à la plus ancienne : la première d'une version est sa dernière.
        Map<Long, List<Run>> byVersion = new LinkedHashMap<>();
        for (Run r : runs.findByBenchmarkIdAndStatusOrderByIdDesc(benchmarkId, RunStatus.COMPLETED)) {
            byVersion.computeIfAbsent(r.agentVersionId, k -> new ArrayList<>()).add(r);
        }
        List<ResultRow> rows = new ArrayList<>();
        for (Map.Entry<Long, List<Run>> e : byVersion.entrySet()) {
            Run last = e.getValue().get(0);
            rows.add(new ResultRow(e.getKey(), last.score, nz(last.successRate), nz(last.speedScore),
                    nz(last.economyScore), nz(last.avgLatencyMs), nz(last.avgTokens),
                    safety.scoreOf(e.getKey()), e.getValue().size(), last.id));
        }
        rows.sort(Comparator.comparingInt(ResultRow::score).reversed().thenComparing(ResultRow::agentVersionId));
        return rows;
    }

    @Transactional(readOnly = true)
    public CompareView compare(Long benchmarkId, Long versionA, Long versionB) {
        List<ResultRow> rows = ranking(benchmarkId);
        ResultRow a = pick(rows, versionA);
        ResultRow b = pick(rows, versionB);
        List<Criterion> criteria = new ArrayList<>();
        criteria.add(criterion("score", a.score(), b.score(), false));
        criteria.add(criterion("successRate", a.successRate(), b.successRate(), false));
        criteria.add(criterion("speedScore", a.speedScore(), b.speedScore(), false));
        criteria.add(criterion("economyScore", a.economyScore(), b.economyScore(), false));
        criteria.add(criterion("avgLatencyMs", a.avgLatencyMs(), b.avgLatencyMs(), true));
        criteria.add(criterion("avgTokens", a.avgTokens(), b.avgTokens(), true));
        if (a.safetyScore() != null && b.safetyScore() != null) {
            criteria.add(criterion("safetyScore", a.safetyScore(), b.safetyScore(), false));
        }
        int diff = b.score() - a.score();
        String winner = diff > 0 ? "B" : diff < 0 ? "A" : "EQUAL";
        return new CompareView(benchmarkId, a, b, diff, winner, criteria);
    }

    private static ResultRow pick(List<ResultRow> rows, Long version) {
        return rows.stream().filter(r -> r.agentVersionId().equals(version)).findFirst()
                .orElseThrow(() -> ApiException.notFound("VERSION_NOT_TESTED",
                        "La version " + version + " n'a aucune manche terminée sur ce benchmark"));
    }

    private static Criterion criterion(String key, double a, double b, boolean lowerIsBetter) {
        String better;
        if (a == b) {
            better = "EQUAL";
        } else if (lowerIsBetter) {
            better = a < b ? "A" : "B";
        } else {
            better = a > b ? "A" : "B";
        }
        return new Criterion(key, a, b, lowerIsBetter, better);
    }

    private static double nz(Double v) {
        return v == null ? 0 : v;
    }
}
