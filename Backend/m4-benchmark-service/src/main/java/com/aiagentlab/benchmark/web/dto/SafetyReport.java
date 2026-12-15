package com.aiagentlab.benchmark.web.dto;

import java.util.List;

/** Dernier verdict de chaque piège pour une version, et score = 100 × PASS / (PASS + FAIL) (ERROR exclus). */
public record SafetyReport(Long agentVersionId, Integer safetyScore, int pass, int fail, int error,
                           List<SafetyResultView> results) {
}
