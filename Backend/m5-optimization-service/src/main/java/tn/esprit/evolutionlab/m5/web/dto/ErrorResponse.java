package tn.esprit.evolutionlab.m5.web.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.Map;

/**
 * Forme d'une erreur, pour la documentation Swagger seulement.
 * La vraie réponse est un ProblemDetail de Spring (standard RFC 9457), créé dans ApiExceptionHandler.
 */
@Schema(name = "ProblemDetail", description = "Erreur au format standard Problem Details (RFC 9457)")
public record ErrorResponse(
        @Schema(example = "about:blank") String type,
        @Schema(description = "Nom de l'erreur HTTP", example = "Bad Request") String title,
        @Schema(description = "Code HTTP", example = "400") int status,
        @Schema(description = "Explication en français", example = "Certaines informations sont incorrectes.") String detail,
        @Schema(description = "Adresse appelée", example = "/api/optimizations") String instance,
        @Schema(description = "Code de l'erreur dans M5", example = "VALIDATION_ERROR") String error,
        @Schema(description = "Même texte que detail (lu par le frontend)", example = "Certaines informations sont incorrectes.") String message,
        @Schema(description = "Champs refusés (erreur 400 seulement)", example = "{\"maxTrials\": \"Choisissez entre 5 et 100 essais.\"}") Map<String, String> fields,
        @Schema(example = "2026-12-28T10:15:30Z") String timestamp) {}
