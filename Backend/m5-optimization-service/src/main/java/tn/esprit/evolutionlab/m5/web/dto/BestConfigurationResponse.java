package tn.esprit.evolutionlab.m5.web.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import tn.esprit.evolutionlab.m5.domain.BestConfiguration;

import java.util.Map;

/** La meilleure configuration trouvée par une optimisation. */
@Schema(description = "La meilleure configuration trouvée, comparée aux réglages de départ")
public record BestConfigurationResponse(
        @Schema(description = "Essai gagnant (0 = les réglages de départ restent les meilleurs)", example = "11") int trialNumber,
        @Schema(description = "Score pendant la recherche", example = "84.0") Double score,
        @Schema(example = "96.0") Double safetyScore,
        @Schema(description = "Score des réglages de départ pendant la recherche", example = "72.5") Double baselineScore,
        @Schema(description = "Score confirmé sur les cas de validation", example = "82.3") Double validatedScore,
        @Schema(description = "Score des réglages de départ sur les mêmes cas de validation", example = "71.0") Double baselineValidatedScore,
        @Schema(description = "Variation entre les tests de validation", example = "1.2") Double validatedStdDev,
        @Schema(description = "VALIDATION_SPLIT si le score a été confirmé, sinon vide", example = "VALIDATION_SPLIT") String validatedOn,
        @Schema(description = "true = le gain est plus grand que le bruit de mesure", example = "true") Boolean significant,
        @Schema(description = "Meilleurs réglages", example = "{\"temperature\": 0.3, \"maxTokens\": 800}") Map<String, Object> params,
        @Schema(description = "true = une version a été créée dans M1", example = "false") boolean appliedToM1,
        @Schema(description = "Version créée dans M1", example = "4") Long appliedVersionId,
        @Schema(description = "true = cette version est activée dans M1", example = "false") boolean activated) {

    public static BestConfigurationResponse of(BestConfiguration b) {
        return new BestConfigurationResponse(b.trialNumber, b.score, b.safetyScore, b.baselineScore, b.validatedScore,
                b.baselineValidatedScore, b.validatedStdDev, b.validatedScore == null ? null : "VALIDATION_SPLIT",
                b.significant, b.params, b.appliedToM1, b.appliedVersionId, b.activated);
    }
}
