package com.aiagentlab.benchmark.web.dto;

import jakarta.validation.constraints.NotNull;

/** mode : OK, DOWN ou TIMEOUT (simulation d'une panne de l'agent, pour les démonstrations). */
public record SimulationRequest(@NotNull String mode) {
}
