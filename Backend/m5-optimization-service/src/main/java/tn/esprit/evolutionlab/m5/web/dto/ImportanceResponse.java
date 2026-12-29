package tn.esprit.evolutionlab.m5.web.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.Map;

/** Importance d'un réglage, calculée par Optuna. */
@Schema(description = "Influence d'un réglage sur le score")
public record ImportanceResponse(
        @Schema(example = "temperature") String param,
        @Schema(description = "Entre 0 et 1 : plus c'est grand, plus le réglage compte", example = "0.62") Number importance) {

    public static ImportanceResponse of(Map<String, Object> row) {
        return new ImportanceResponse((String) row.get("param"), (Number) row.get("importance"));
    }
}
