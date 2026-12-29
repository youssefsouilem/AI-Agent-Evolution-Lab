package tn.esprit.evolutionlab.m5.client.dto;

import java.util.Map;

/** Corps de POST /api/benchmarks/runs (contrat M4). split : OPTIMIZATION ou VALIDATION. */
public record RunRequest(Long benchmarkId, Long agentId, Long baseVersionId, Map<String, Object> params,
                         String split, Long studyId, Integer trialNumber) {}
