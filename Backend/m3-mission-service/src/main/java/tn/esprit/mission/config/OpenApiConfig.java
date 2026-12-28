package tn.esprit.mission.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI missionApi() {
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
            .description("Jeton d'accès Keycloak ai-lab ; coller uniquement le jeton, sans le préfixe Bearer.")))
            .addSecurityItem(new SecurityRequirement().addList("keycloakBearer"));
    }
}
