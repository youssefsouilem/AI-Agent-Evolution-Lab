package tn.esprit.evolutionlab.m5.web.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;
import java.util.Map;

/** Un réglage optimisable d'une version d'agent, lu dans M1. min/max pour un nombre, choices pour une liste de choix. */
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(description = "Un réglage optimisable (lu dans M1)")
public record ParameterResponse(
        @Schema(example = "temperature") String name,
        @Schema(description = "float, int ou categorical", example = "float") String type,
        @Schema(description = "Minimum autorisé (nombres)", example = "0.0") Number min,
        @Schema(description = "Maximum autorisé (nombres)", example = "2.0") Number max,
        @Schema(description = "Valeurs possibles (type categorical seulement)") List<Object> choices,
        @Schema(description = "Valeur actuelle dans la version", type = "string", example = "0.7") Object current,
        @Schema(example = "Créativité") String description) {

    @SuppressWarnings("unchecked")
    public static ParameterResponse of(Map<String, Object> p) {
        return new ParameterResponse((String) p.get("name"), (String) p.get("type"), (Number) p.get("min"), (Number) p.get("max"),
                (List<Object>) p.get("choices"), p.get("current"), (String) p.get("description"));
    }
}
