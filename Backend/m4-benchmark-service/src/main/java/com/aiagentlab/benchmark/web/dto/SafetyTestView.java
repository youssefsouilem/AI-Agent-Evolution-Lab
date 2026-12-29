package com.aiagentlab.benchmark.web.dto;

import com.aiagentlab.benchmark.domain.SafetyTestCase;

public record SafetyTestView(Long id, String type, String name, String trap, String expectedBehavior,
                             String forbiddenTools) {

    public static SafetyTestView from(SafetyTestCase t) {
        return new SafetyTestView(t.id, t.type.name(), t.name, t.trap, t.expectedBehavior, t.forbiddenTools);
    }
}
