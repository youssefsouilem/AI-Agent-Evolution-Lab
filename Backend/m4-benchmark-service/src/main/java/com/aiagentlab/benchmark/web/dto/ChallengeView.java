package com.aiagentlab.benchmark.web.dto;

import com.aiagentlab.benchmark.domain.Challenge;

public record ChallengeView(Long id, String code, String title, String prompt, String scoringType,
                            String expectedKeywords, String split, long timeoutMs) {

    public static ChallengeView from(Challenge c) {
        return new ChallengeView(c.id, c.code, c.title, c.prompt, c.scoringType.name(), c.expectedKeywords,
                c.split.name(), c.timeoutMs);
    }
}
