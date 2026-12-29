package com.esprit.microservice.mcpsecurity.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI m2OpenApi() {
        return new OpenAPI()
                .info(new Info().title("M2 - MCP & Security").version("1.0")
                        .description("Serveurs MCP, catalogue d'outils et permissions des agents. "
                                + "Rôle ADMIN pour gérer les serveurs, les outils et les droits ; rôle USER pour consulter et exécuter."))
                .components(new Components().addSecuritySchemes("bearer",
                        new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")
                                .description("Jeton Keycloak (realm ai-lab) : coller l'access_token")))
                .addSecurityItem(new SecurityRequirement().addList("bearer"));
    }
}
