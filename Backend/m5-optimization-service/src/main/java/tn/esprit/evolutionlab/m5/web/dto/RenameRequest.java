package tn.esprit.evolutionlab.m5.web.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/** Corps du PATCH : le nouveau nom. */
@Schema(description = "Nouveau nom de l'optimisation")
public record RenameRequest(
        @Schema(description = "80 caractères maximum", example = "Agent ventes - version finale", maxLength = 80,
                requiredMode = Schema.RequiredMode.REQUIRED) String name) {}
