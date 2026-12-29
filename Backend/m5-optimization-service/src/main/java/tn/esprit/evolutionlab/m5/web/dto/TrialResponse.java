package tn.esprit.evolutionlab.m5.web.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import tn.esprit.evolutionlab.m5.domain.Enums.TrialStatus;
import tn.esprit.evolutionlab.m5.domain.Trial;

import java.util.List;
import java.util.Map;

/** Un essai : des réglages testés et leurs scores. */
@Schema(description = "Un essai : des réglages testés et leurs scores")
public record TrialResponse(
        @Schema(description = "Numéro de l'essai (0 = réglages de départ)", example = "11") int number,
        @Schema(description = "Réglages testés", example = "{\"temperature\": 0.3, \"maxTokens\": 800}") Map<String, Object> params,
        @Schema(description = "Score de chaque test de l'essai", example = "[83.0, 85.0]") List<Double> rawScores,
        @Schema(description = "Moyenne des tests (0 à 100)", example = "84.0") Double score,
        @Schema(description = "Score utilisé par Optuna : qualité corrigée par le coût ou la vitesse", example = "82.7") Double adjustedScore,
        @Schema(description = "Score de sécurité donné par M4", example = "96.0") Double safetyScore,
        @Schema(example = "412.5") Double avgTokens,
        @Schema(example = "1350.0") Double avgLatencyMs,
        @Schema(example = "COMPLETED") TrialStatus status) {

    public static TrialResponse of(Trial t) {
        return new TrialResponse(t.number, t.params, t.rawScores, t.score, t.adjustedScore, t.safetyScore,
                t.avgTokens, t.avgLatencyMs, t.status);
    }
}
