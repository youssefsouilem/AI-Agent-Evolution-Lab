package com.aiagentlab.benchmark.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Documentation Swagger de M4 : http://localhost:8084/swagger-ui.html */
@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI m4OpenApi() {
        return new OpenAPI().info(new Info()
                .title("M4 - Benchmark & Safety")
                .version("0.1.0")
                .description("Benchmarks, défis, manches d'évaluation, tests de sécurité et demandes d'approbation. "
                        + "Avec SECURITY_ENABLED=true : bouton « Authorize », coller le jeton Keycloak (access_token). "
                        + "Sinon (développement) : en-têtes X-User et X-Role."))
                .components(new Components().addSecuritySchemes("bearerAuth",
                        new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")
                                .description("Jeton Keycloak (realm ai-lab)")))
                .addSecurityItem(new SecurityRequirement().addList("bearerAuth"));
    }
}
