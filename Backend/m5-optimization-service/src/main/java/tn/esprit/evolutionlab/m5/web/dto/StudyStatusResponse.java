package tn.esprit.evolutionlab.m5.web.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import tn.esprit.evolutionlab.m5.domain.Enums.StudyStatus;

/** Réponse courte après une création, une modification, une annulation ou une relance. */
@Schema(description = "Identifiant et statut de l'optimisation")
public record StudyStatusResponse(@Schema(example = "12") Long id, @Schema(example = "PENDING") StudyStatus status) {}
