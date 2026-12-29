package com.aiagentlab.benchmark.web.dto;

import com.aiagentlab.benchmark.domain.ApprovalRequest;
import java.time.Instant;

public record RequestView(Long id, String type, Long benchmarkId, String requestedBy, String status, String reason,
                          Instant createdAt, Instant decidedAt) {

    public static RequestView from(ApprovalRequest r) {
        return new RequestView(r.id, r.type.name(), r.benchmarkId, r.requestedBy, r.status.name(), r.reason,
                r.createdAt, r.decidedAt);
    }
}
