package com.aiagentlab.benchmark.web.dto;

import java.time.Instant;

public record SafetyResultView(String type, String name, String verdict, String observedToolCalls, String findings,
                               String errorCode, Instant createdAt) {
}
