package com.aiagentlab.benchmark.web.dto;

import java.util.List;

/** Duel entre deux versions testées : référence A contre candidat B. */
public record CompareView(Long benchmarkId, ResultRow a, ResultRow b, int scoreDiff, String winner,
                          List<Criterion> criteria) {
}
