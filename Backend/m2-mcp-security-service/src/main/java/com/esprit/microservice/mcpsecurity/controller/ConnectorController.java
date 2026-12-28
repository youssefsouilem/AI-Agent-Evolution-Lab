package com.esprit.microservice.mcpsecurity.controller;

import com.esprit.microservice.mcpsecurity.dto.Dtos.ConnectRequest;
import com.esprit.microservice.mcpsecurity.dto.Dtos.ConnectResponse;
import com.esprit.microservice.mcpsecurity.dto.Dtos.ConnectorResponse;
import com.esprit.microservice.mcpsecurity.dto.Dtos.TestResponse;
import com.esprit.microservice.mcpsecurity.service.ConnectorService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.http.ProblemDetail;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/connectors")
@Tag(name = "Connecteurs", description = "Galerie GitHub, Gmail, Google Drive... (administrateur)")
@ApiResponse(responseCode = "401", description = "Jeton absent ou invalide", content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
@ApiResponse(responseCode = "403", description = "Réservé à l'administrateur", content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
@PreAuthorize("hasRole('ADMIN')")
public class ConnectorController {

    private final ConnectorService service;

    public ConnectorController(ConnectorService service) {
        this.service = service;
    }

    @Operation(summary = "Lister la galerie de connecteurs et leur état de connexion")
    @ApiResponse(responseCode = "200", description = "Galerie")
    @GetMapping
    public List<ConnectorResponse> list() {
        return service.list();
    }

    @Operation(summary = "Tester la connexion sans rien enregistrer")
    @ApiResponse(responseCode = "200", description = "Résultat du test (ok = true ou false)")
    @ApiResponse(responseCode = "400", description = "Adresse manquante ou invalide", content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = "Connecteur inconnu", content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @PostMapping("/{id}/test")
    public TestResponse test(@PathVariable String id, @RequestBody ConnectRequest request) {
        return service.test(id, request);
    }

    @Operation(summary = "Connecter un connecteur (jeton chiffré) et découvrir ses outils")
    @ApiResponse(responseCode = "200", description = "Connecteur enregistré, outils découverts")
    @ApiResponse(responseCode = "400", description = "Adresse manquante ou invalide", content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = "Connecteur inconnu", content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "502", description = "Serveur MCP injoignable", content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @PostMapping("/{id}/connect")
    public ConnectResponse connect(@PathVariable String id, @RequestBody ConnectRequest request) {
        return service.connect(id, request);
    }
}
