package com.aiagentlab.benchmark.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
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
                        + "En-têtes de test : X-User (nom) et X-Role (USER ou ADMIN) en attendant Keycloak."));
    }
}
