package tn.esprit.evolutionlab.m5.config;

import io.swagger.v3.core.converter.ModelConverters;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import tn.esprit.evolutionlab.m5.web.dto.ErrorResponse;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Documentation Swagger de M5, par la Gateway : http://localhost:8089/swagger-ui.html (choisir "M5 - Optimization").
 * Bouton "Authorize" : coller le jeton Keycloak (access_token) pour tester les routes protégées.
 */
@Configuration
public class OpenApiConfig {
    @Bean
    public OpenAPI m5OpenApi() {
        Components components = new Components()
                .addSecuritySchemes("bearerAuth", new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")
                        .description("Jeton Keycloak (realm ai-lab)"))
                // Réponses d'erreur communes : les contrôleurs les utilisent avec @ApiResponse(responseCode = "404", ref = "NotFound")
                .addResponses("BadRequest", error(HttpStatus.BAD_REQUEST, "Informations manquantes ou incorrectes", "VALIDATION_ERROR",
                        "Certaines informations sont incorrectes.", Map.of("maxTrials", "Choisissez entre 5 et 100 essais.")))
                .addResponses("Unauthorized", error(HttpStatus.UNAUTHORIZED, "Pas de jeton, ou jeton invalide", "UNAUTHORIZED",
                        "Vous devez vous connecter.", null))
                .addResponses("Forbidden", error(HttpStatus.FORBIDDEN, "Rôle insuffisant", "FORBIDDEN",
                        "Vous n'avez pas le droit d'effectuer cette action.", null))
                .addResponses("NotFound", error(HttpStatus.NOT_FOUND, "Élément introuvable (ou appartenant à un autre utilisateur)", "NOT_FOUND",
                        "Cette optimisation est introuvable.", null))
                .addResponses("Conflict", error(HttpStatus.CONFLICT, "Action impossible dans l'état actuel", "CONFLICT",
                        "Cette étude est en cours : arrêtez-la d'abord.", null))
                .addResponses("ServiceUnavailable", error(HttpStatus.SERVICE_UNAVAILABLE, "M1, M4 ou le moteur Optuna ne répond pas", "SERVICE_UNAVAILABLE",
                        "Le service des agents est temporairement indisponible.", null));

        return new OpenAPI()
                .info(new Info()
                        .title("M5 – Optimization Service")
                        .version("1.0.0")
                        .description("Optimisation des réglages des agents avec Optuna. "
                                + "CRUD des optimisations, résultats, application du meilleur réglage, routes administrateur."))
                .components(components)
                .addSecurityItem(new SecurityRequirement().addList("bearerAuth"));
    }

    /** Forme commune de toutes les erreurs (voir ErrorResponse). */
    private static final Schema<?> PROBLEM = ModelConverters.getInstance().read(ErrorResponse.class).get("ProblemDetail");

    /** Une réponse d'erreur au format Problem Details, avec un exemple. */
    private static ApiResponse error(HttpStatus status, String description, String code, String message, Map<String, String> fields) {
        Map<String, Object> example = new LinkedHashMap<>();
        example.put("type", "about:blank");
        example.put("title", status.getReasonPhrase());
        example.put("status", status.value());
        example.put("detail", message);
        example.put("instance", "/api/optimizations");
        example.put("error", code);
        example.put("message", message);
        if (fields != null) example.put("fields", fields);
        example.put("timestamp", "2026-12-28T10:15:30Z");
        return new ApiResponse().description(description).content(new Content().addMediaType("application/problem+json",
                new MediaType().schema(PROBLEM).example(example)));
    }
}
