package tn.esprit.evolutionlab.m5.web.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/** Résultat de "Appliquer le meilleur réglage". */
@Schema(description = "Version créée dans M1")
public record ApplyResponse(
        @Schema(description = "Version créée dans M1", example = "4") Long versionId,
        @Schema(example = "true") boolean appliedToM1,
        @Schema(description = "true = la version est activée", example = "false") boolean activated) {}
