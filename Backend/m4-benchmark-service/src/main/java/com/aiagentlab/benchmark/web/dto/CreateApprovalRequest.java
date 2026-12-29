package com.aiagentlab.benchmark.web.dto;

import com.aiagentlab.benchmark.domain.RequestType;
import jakarta.validation.constraints.NotNull;

public record CreateApprovalRequest(@NotNull RequestType type) {
}
