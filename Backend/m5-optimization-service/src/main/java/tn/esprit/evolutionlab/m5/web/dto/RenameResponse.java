package tn.esprit.evolutionlab.m5.web.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/** Réponse du PATCH. */
@Schema(description = "Optimisation renommée")
public record RenameResponse(@Schema(example = "12") Long id, @Schema(example = "Agent ventes - version finale") String name) {}
