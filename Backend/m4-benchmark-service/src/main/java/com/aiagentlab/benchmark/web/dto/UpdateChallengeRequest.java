package com.aiagentlab.benchmark.web.dto;

import com.aiagentlab.benchmark.domain.Split;
import jakarta.validation.constraints.Min;

/** Change le jeu (entraînement / examen final) ou le délai maximum d'un défi. */
public record UpdateChallengeRequest(Split split, @Min(1000) Long timeoutMs) {
}
