package tn.esprit.evolutionlab.m5.web.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import tn.esprit.evolutionlab.m5.domain.Enums.StudyStatus;

import java.time.Instant;
import java.util.Map;

/** Une optimisation, telle qu'elle est envoyée au frontend (liste et détail). Construite par StudyView. */
@Schema(description = "Une optimisation : sa configuration, son avancement et ses scores")
public record StudyResponse(
        @Schema(example = "12") Long id,
        @Schema(example = "Agent ventes - qualité et coût") String name,
        @Schema(description = "Identifiant Keycloak du propriétaire", example = "3f0c2a1e-7b1d-4c55-9f0a-2d6c1b8e4a77") String ownerId,
        @Schema(example = "roua") String ownerName,
        @Schema(description = "Agent optimisé (dans M1)", example = "1") Long agentId,
        @Schema(example = "Agent ventes") String agentName,
        @Schema(description = "Version de départ de l'agent (dans M1)", example = "3") Long baseVersionId,
        @Schema(description = "Jeu de tests utilisé (dans M4)", example = "2") Long benchmarkId,
        @Schema(example = "Questions clients") String benchmarkName,
        @Schema(example = "COMPLETED") StudyStatus status,
        @Schema(description = "SEARCH = recherche des réglages, VALIDATION = confirmation finale", example = "SEARCH") String phase,
        @Schema(example = "30") int maxTrials,
        @Schema(description = "QUALITY, QUALITY_COST ou QUALITY_SPEED", example = "QUALITY_COST") String objective,
        @Schema(description = "Nombre de tests par essai", example = "2") int repeatsPerTrial,
        @Schema(description = "Score de sécurité minimum (0 à 100)", example = "90") int minSafetyScore,
        EarlyStopResponse earlyStop,
        @Schema(example = "120") int maxDurationMinutes,
        @Schema(description = "Limite de tokens (vide = pas de limite)", example = "200000") Long maxTotalTokens,
        @Schema(description = "Méthode d'Optuna : TPE ou RANDOM", example = "TPE") String sampler,
        @Schema(example = "42") Long seed,
        @Schema(description = "Réglages à optimiser et leurs limites",
                example = "{\"temperature\": {\"type\": \"float\", \"low\": 0.0, \"high\": 1.0}}") Map<String, Object> searchSpace,
        @Schema(description = "Nombre d'essais terminés", example = "18") long completedTrials,
        @Schema(description = "Score des réglages de départ (essai 0)", example = "72.5") Double baselineScore,
        @Schema(example = "84.0") Double bestScore,
        @Schema(example = "11") Integer bestTrialNumber,
        @Schema(example = "96.0") Double bestSafetyScore,
        @Schema(example = "81.0") Double lastScore,
        @Schema(description = "Raison de l'arrêt", example = "CONVERGED") String stopReason,
        @Schema(description = "Cause de l'échec (seulement si status = FAILED)") String failureReason,
        @Schema(description = "Dernière erreur au moment d'appliquer le résultat dans M1") String lastApplyError,
        @Schema(description = "État de la convergence calculé par Optuna (seulement pendant la recherche)",
                example = "{\"converged\": false}") Map<String, Object> convergence,
        @Schema(example = "2026-12-28T10:15:30Z") Instant createdAt,
        @Schema(example = "2026-12-28T10:15:32Z") Instant startedAt,
        @Schema(example = "2026-12-28T10:48:05Z") Instant finishedAt,
        @JsonInclude(JsonInclude.Include.NON_NULL)
        @Schema(description = "Lien MLflow (seulement pour l'administrateur, si MLflow est configuré)") String mlflowUrl) {

    /** Règle d'arrêt anticipé. */
    @Schema(description = "Règle d'arrêt anticipé")
    public record EarlyStopResponse(
            @Schema(description = "AUTO, PATIENCE ou OFF", example = "PATIENCE") String mode,
            @JsonInclude(JsonInclude.Include.NON_NULL)
            @Schema(description = "Nombre d'essais sans progrès avant l'arrêt (mode PATIENCE)", example = "8") Integer patience) {}
}
