package com.esprit.microservice.mcpsecurity.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Atelier Config Server : affiche le message lu dans le serveur de configuration.
 * @RefreshScope : après POST /actuator/refresh, le nouveau message est pris sans redémarrer M2.
 */
@RestController
@RefreshScope
@Tag(name = "Configuration")
public class WelcomeController {

    @Value("${welcome.message}")
    private String welcomeMessage;

    @GetMapping("/welcome")
    @Operation(summary = "Message de bienvenue lu dans le Config Server")
    @SecurityRequirements
    public String welcome() {
        return welcomeMessage;
    }
}
