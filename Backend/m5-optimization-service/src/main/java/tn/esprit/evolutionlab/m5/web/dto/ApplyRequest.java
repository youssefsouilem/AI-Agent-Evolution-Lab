package tn.esprit.evolutionlab.m5.web.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/** Corps (facultatif) de "Appliquer le meilleur réglage". */
@Schema(description = "Options pour appliquer le meilleur réglage")
public record ApplyRequest(
        @Schema(description = "true = activer tout de suite la nouvelle version dans M1", example = "false", defaultValue = "false") Boolean activate) {}
