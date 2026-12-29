package tn.esprit.evolutionlab.m5.web.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

/** État des services dont M5 dépend (administrateur). */
@Schema(description = "État des services liés à M5, capacité et limites")
public record HealthResponse(List<ServiceStatus> services, Capacity capacity, Limits limits) {

    @Schema(description = "État d'un service")
    public record ServiceStatus(
            @Schema(example = "M4") String key,
            @Schema(example = "Service de test (M4)") String name,
            @Schema(description = "UP, DEGRADED ou DOWN", example = "UP") String status,
            @Schema(example = "Teste les agents et donne les scores.") String detail) {}

    @Schema(description = "Optimisations en cours et en attente")
    public record Capacity(@Schema(example = "1") long running, @Schema(example = "2") int max, @Schema(example = "0") long pending) {}

    @Schema(description = "Limites appliquées par M5")
    public record Limits(
            @Schema(description = "Optimisations actives par agent et par utilisateur", example = "1") int activePerAgent,
            @Schema(description = "Optimisations en même temps", example = "2") int simultaneous,
            @Schema(example = "5") int minTrials, @Schema(example = "100") int maxTrials,
            @Schema(example = "120") int maxDurationMinutes) {}
}
