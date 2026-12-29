package tn.esprit.mission.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.security.OAuthFlows;
import io.swagger.v3.oas.models.security.OAuthFlow;
import io.swagger.v3.oas.models.security.Scopes;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springdoc.core.customizers.OpenApiCustomizer;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.responses.ApiResponse;

@Configuration
public class OpenApiConfig {

    /** Documenter les erreurs communes sans changer les réponses HTTP de l'application. */
    @Bean
    public OpenApiCustomizer missionResponses() {
        return api -> api.getPaths().forEach((path, item) -> item.readOperationsMap().forEach((method, operation) -> {
            var responses = operation.getResponses();
            // Spring Security peut refuser une requête avant le controller, sans corps JSON.
            responses.putIfAbsent("401", new ApiResponse().description("JWT absent, expiré ou invalide. Renouveler l'autorisation Keycloak."));
            responses.putIfAbsent("403", new ApiResponse().description("Rôle insuffisant ou accès interdit à cette ressource. Le corps peut être vide si le refus vient des filtres de sécurité."));
            if (operation.getRequestBody() != null || operation.getParameters() != null && !operation.getParameters().isEmpty()) {
                responses.putIfAbsent("400", problem("Paramètres, données JSON ou règles métier invalides."));
            }
            if (path.contains("{") || path.equals("/api/monitoring/check")) {
                responses.putIfAbsent("404", problem("Mission, exécution ou agent introuvable."));
            }
            if (path.contains("agent-catalog") || path.endsWith("/generate") || path.contains("/proposals")
                    || path.equals("/api/monitoring/check")) {
                responses.putIfAbsent("502", problem("Service distant inaccessible ou réponse incompatible (M1, moteur ou M6 selon l'opération)."));
            }
            if (path.endsWith("/execute") || path.endsWith("/resume")) {
                responses.putIfAbsent("409", problem("État incompatible : opération déjà en cours ou exécution non suspendue."));
            }
            if (path.equals("/api/monitoring/check")) {
                responses.putIfAbsent("503", problem("M6 indisponible ou authentification distante refusée."));
            }
        }));
    }

    private static ApiResponse problem(String description) {
        return new ApiResponse().description(description).content(new Content().addMediaType(
            "application/problem+json", new MediaType().schema(new Schema<>().$ref("#/components/schemas/ProblemDetail"))));
    }

    @Bean
    public OpenAPI missionApi(@org.springframework.beans.factory.annotation.Value("${security.issuer-uri:http://localhost:8180/realms/ai-lab}") String issuer) {
        return new OpenAPI().info(
            new Info()
                .title("AI Agent Evolution Lab - M3 Missions")
                .version("1.0.0")
                .description(
                    "Gestion des missions et workflows, agents M1 et orchestration LangGraph. Avec le profil keycloak, utiliser un jeton du realm ai-lab contenant l'audience m3-mission-service."
                )
        ).servers(java.util.List.of(new io.swagger.v3.oas.models.servers.Server().url("/m3")
            .description("API M3 via la Gateway commune"))).components(new Components().addSecuritySchemes("keycloakBearer", new SecurityScheme()
            .type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")
            .description("Jeton d'accès Keycloak ai-lab ; coller uniquement le jeton, sans le préfixe Bearer."))
            .addSecuritySchemes("keycloakLogin", new SecurityScheme()
                .type(SecurityScheme.Type.OAUTH2)
                .description("Connexion Keycloak avec Authorization Code et PKCE, sans secret de client.")
                .flows(new OAuthFlows().authorizationCode(new OAuthFlow()
                    .authorizationUrl(issuer + "/protocol/openid-connect/auth")
                    .tokenUrl(issuer + "/protocol/openid-connect/token")
                    .scopes(new Scopes().addString("openid", "Connexion Keycloak"))))))
            .addSecurityItem(new SecurityRequirement().addList("keycloakBearer"))
            .addSecurityItem(new SecurityRequirement().addList("keycloakLogin", java.util.List.of("openid")));
    }
}
