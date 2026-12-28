package tn.esprit.evolutionlab.m5.web.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import org.springframework.data.domain.Page;

import java.util.List;

/** Une page de résultats (liste des optimisations, liste des essais). */
@Schema(description = "Une page de résultats")
public record PageResponse<T>(
        @Schema(description = "Éléments de la page") List<T> content,
        @Schema(description = "Numéro de la page (commence à 0)", example = "0") int page,
        @Schema(description = "Taille de la page", example = "10") int size,
        @Schema(description = "Nombre total d'éléments", example = "42") long totalElements) {

    /** Garde les informations de la page lue en base, avec le contenu déjà transformé en DTO. */
    public static <T> PageResponse<T> of(Page<?> page, List<T> content) {
        return new PageResponse<>(content, page.getNumber(), page.getSize(), page.getTotalElements());
    }
}
