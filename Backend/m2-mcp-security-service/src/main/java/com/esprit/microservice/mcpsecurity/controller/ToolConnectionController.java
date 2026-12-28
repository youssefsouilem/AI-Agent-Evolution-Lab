package com.esprit.microservice.mcpsecurity.controller;

import com.esprit.microservice.mcpsecurity.dto.Dtos.OutilResponse;
import com.esprit.microservice.mcpsecurity.dto.Dtos.ServeurRequest;
import com.esprit.microservice.mcpsecurity.dto.Dtos.ServeurResponse;
import com.esprit.microservice.mcpsecurity.service.ServeurMcpService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/tool-connections")
@Tag(name = "Serveurs MCP", description = "Connexion des serveurs MCP et découverte de leurs outils (administrateur)")
@ApiResponse(responseCode = "401", description = "Jeton absent ou invalide", content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
@ApiResponse(responseCode = "403", description = "Réservé à l'administrateur", content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
@PreAuthorize("hasRole('ADMIN')")
public class ToolConnectionController {

    private final ServeurMcpService service;

    public ToolConnectionController(ServeurMcpService service) {
        this.service = service;
    }

    @Operation(summary = "Lister les serveurs MCP")
    @ApiResponse(responseCode = "200", description = "Liste des serveurs")
    @GetMapping
    public List<ServeurResponse> list() {
        return service.list();
    }

    @Operation(summary = "Ajouter une connexion MCP")
    @ApiResponse(responseCode = "201", description = "Serveur ajouté")
    @ApiResponse(responseCode = "400", description = "Données invalides", content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "422", description = "Transport non géré", content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ServeurResponse create(@Valid @RequestBody ServeurRequest request) {
        return service.create(request);
    }

    @Operation(summary = "Lire un serveur MCP")
    @ApiResponse(responseCode = "200", description = "Serveur")
    @ApiResponse(responseCode = "404", description = "Serveur introuvable", content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @GetMapping("/{id}")
    public ServeurResponse get(@PathVariable Long id) {
        return service.get(id);
    }

    @Operation(summary = "Modifier un serveur MCP (jeton vide = jeton actuel conservé)")
    @ApiResponse(responseCode = "200", description = "Serveur modifié")
    @ApiResponse(responseCode = "400", description = "Données invalides", content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = "Serveur introuvable", content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "422", description = "Transport non géré", content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @PutMapping("/{id}")
    public ServeurResponse update(@PathVariable Long id, @Valid @RequestBody ServeurRequest request) {
        return service.update(id, request);
    }

    @Operation(summary = "Supprimer un serveur MCP, ses outils et leurs autorisations")
    @ApiResponse(responseCode = "204", description = "Serveur supprimé")
    @ApiResponse(responseCode = "404", description = "Serveur introuvable", content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        service.delete(id);
    }

    @Operation(summary = "Découvrir les outils exposés par un serveur MCP")
    @ApiResponse(responseCode = "200", description = "Outils du serveur")
    @ApiResponse(responseCode = "404", description = "Serveur introuvable", content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "502", description = "Serveur MCP injoignable", content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @PostMapping("/{id}/discover")
    public List<OutilResponse> discover(@PathVariable Long id) {
        return service.discover(id);
    }
}
