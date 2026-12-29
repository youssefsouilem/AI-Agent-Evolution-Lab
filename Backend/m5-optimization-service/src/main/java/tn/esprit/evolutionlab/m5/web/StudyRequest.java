package tn.esprit.evolutionlab.m5.web;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.Map;

/** Corps du POST (création) et du PUT (modification). Voir contrat 7.2. Les règles sont vérifiées dans StudyValidator. */
@Schema(description = "Configuration d'une optimisation. Seuls name, searchSpace et, à la création, "
        + "agentId, baseVersionId et benchmarkId sont obligatoires.",
        example = """
                {
                  "name": "Agent ventes - qualité et coût",
                  "agentId": 1,
                  "baseVersionId": 1,
                  "benchmarkId": 1,
                  "maxTrials": 10,
                  "objective": "QUALITY_COST",
                  "repeatsPerTrial": 2,
                  "minSafetyScore": 90,
                  "earlyStop": { "mode": "PATIENCE", "patience": 5 },
                  "maxDurationMinutes": 120,
                  "sampler": "TPE",
                  "seed": 42,
                  "searchSpace": {
                    "temperature": { "low": 0.0, "high": 1.0 },
                    "maxTokens": { "low": 256, "high": 1024 }
                  }
                }""")
public record StudyRequest(
        @Schema(description = "Nom de l'optimisation", maxLength = 80, requiredMode = Schema.RequiredMode.REQUIRED) String name,
        @Schema(description = "Agent à optimiser (dans M1)") Long agentId,
        @Schema(description = "Version de départ de l'agent (dans M1)") Long baseVersionId,
        @Schema(description = "Jeu de tests (dans M4)") Long benchmarkId,
        @Schema(description = "Nombre maximum d'essais", minimum = "5", maximum = "100", defaultValue = "30") Integer maxTrials,
        @Schema(description = "Ce qu'on veut améliorer", allowableValues = {"QUALITY", "QUALITY_COST", "QUALITY_SPEED"}, defaultValue = "QUALITY_COST") String objective,
        @Schema(description = "Tests par essai", minimum = "1", maximum = "5", defaultValue = "2") Integer repeatsPerTrial,
        @Schema(description = "Score de sécurité minimum", minimum = "0", maximum = "100", defaultValue = "90") Integer minSafetyScore,
        EarlyStop earlyStop,
        @Schema(description = "Durée maximum en minutes", minimum = "10", maximum = "480", defaultValue = "120") Integer maxDurationMinutes,
        @Schema(description = "Limite de tokens (vide = pas de limite)") Long maxTotalTokens,
        @Schema(description = "Méthode d'Optuna", allowableValues = {"TPE", "RANDOM"}, defaultValue = "TPE") String sampler,
        @Schema(description = "Graine du hasard, pour refaire la même recherche (vide = au hasard)") Long seed,
        @Schema(description = "Réglages à optimiser : low et high pour un nombre, choices (2 valeurs minimum) pour une liste",
                requiredMode = Schema.RequiredMode.REQUIRED) Map<String, Map<String, Object>> searchSpace) {

    @Schema(description = "Arrêt anticipé")
    public record EarlyStop(
            @Schema(description = "AUTO = convergence, PATIENCE = après N essais sans progrès, OFF = jamais",
                    allowableValues = {"AUTO", "PATIENCE", "OFF"}, defaultValue = "AUTO") String mode,
            @Schema(description = "Essais sans progrès (mode PATIENCE seulement)", minimum = "3", maximum = "20") Integer patience) {}
}
