package tn.esprit.evolutionlab.m5.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Documentation Swagger de M5 : http://localhost:8085/swagger-ui/index.html
 * Bouton "Authorize" : coller le jeton Keycloak (access_token) pour tester les routes protégées.
 */
@Configuration
public class OpenApiConfig {
    @Bean
    public OpenAPI m5OpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("M5 – Optimization Service")
                        .version("1.0.0")
                        .description("Optimisation des réglages des agents avec Optuna. "
                                + "CRUD des optimisations, résultats, application du meilleur réglage, routes administrateur."))
                .components(new Components().addSecuritySchemes("bearerAuth",
                        new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")
                                .description("Jeton Keycloak (realm evolution-lab)")))
                .addSecurityItem(new SecurityRequirement().addList("bearerAuth"));
    }
}
