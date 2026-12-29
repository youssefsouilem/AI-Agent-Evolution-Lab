package tn.esprit.evolutionlab.m5.web.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/** Nombre d'optimisations par statut (administrateur). */
@Schema(description = "Nombre d'optimisations par statut")
public record StatsResponse(
        @Schema(example = "42") long total, @Schema(example = "1") long running, @Schema(example = "2") long pending,
        @Schema(example = "3") long failed, @Schema(example = "34") long completed, @Schema(example = "2") long cancelled) {}
