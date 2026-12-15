package tn.esprit.evolutionlab.m5.web;

import java.util.Map;

/** Corps du POST (création) et du PUT (modification). Voir contrat 7.2. */
public record StudyRequest(
        String name, Long agentId, Long baseVersionId, Long benchmarkId, Integer maxTrials, String objective,
        Integer repeatsPerTrial, Integer minSafetyScore, EarlyStop earlyStop, Integer maxDurationMinutes,
        Long maxTotalTokens, String sampler, Long seed, Map<String, Map<String, Object>> searchSpace) {

    public record EarlyStop(String mode, Integer patience) {}
}
