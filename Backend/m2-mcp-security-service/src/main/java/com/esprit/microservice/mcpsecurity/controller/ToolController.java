package com.esprit.microservice.mcpsecurity.controller;

import com.esprit.microservice.mcpsecurity.dto.Dtos.AuthorizeRequest;
import com.esprit.microservice.mcpsecurity.dto.Dtos.AuthorizeResponse;
import com.esprit.microservice.mcpsecurity.dto.Dtos.ExecuteRequest;
import com.esprit.microservice.mcpsecurity.dto.Dtos.ExecuteResponse;
import com.esprit.microservice.mcpsecurity.dto.Dtos.OutilResponse;
import com.esprit.microservice.mcpsecurity.dto.Dtos.OutilUpdateRequest;
import com.esprit.microservice.mcpsecurity.dto.Dtos.PermissionsRequest;
import com.esprit.microservice.mcpsecurity.dto.Dtos.PermissionsResponse;
import com.esprit.microservice.mcpsecurity.service.OutilService;
import com.esprit.microservice.mcpsecurity.service.PermissionService;
import com.esprit.microservice.mcpsecurity.service.ToolExecutionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.ProblemDetail;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Tag(name = "Outils MCP", description = "Catalogue, permissions, autorisation et exécution des outils")
@ApiResponse(responseCode = "401", description = "Jeton absent ou invalide", content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
@ApiResponse(responseCode = "403", description = "Mauvais rôle, agent d'un autre utilisateur ou outil non autorisé", content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
public class ToolController {

    private final OutilService outilService;
    private final PermissionService permissionService;
    private final ToolExecutionService executionService;

    public ToolController(OutilService outilService, PermissionService permissionService,
                          ToolExecutionService executionService) {
        this.outilService = outilService;
        this.permissionService = permissionService;
        this.executionService = executionService;
    }

    @Operation(summary = "Consulter le catalogue (agentId optionnel : indique les outils autorisés pour cet agent)")
    @ApiResponse(responseCode = "200", description = "Catalogue")
    @GetMapping("/api/tools")
    public List<OutilResponse> catalog(@RequestParam(required = false) String agentId) {
        return outilService.list(agentId);
    }

    @Operation(summary = "Lire un outil")
    @ApiResponse(responseCode = "200", description = "Outil")
    @ApiResponse(responseCode = "404", description = "Outil introuvable", content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @GetMapping("/api/tools/{id}")
    public OutilResponse get(@PathVariable Long id) {
        return outilService.get(id);
    }

    @Operation(summary = "Activer ou désactiver un outil")
    @ApiResponse(responseCode = "200", description = "Outil modifié")
    @ApiResponse(responseCode = "400", description = "Données invalides", content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = "Outil introuvable", content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @PutMapping("/api/tools/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public OutilResponse update(@PathVariable Long id, @Valid @RequestBody OutilUpdateRequest request) {
        return outilService.setActif(id, request.actif());
    }

    @Operation(summary = "Lire les permissions d'un outil")
    @ApiResponse(responseCode = "200", description = "Permissions")
    @ApiResponse(responseCode = "404", description = "Outil introuvable", content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @GetMapping("/api/tools/{id}/permissions")
    @PreAuthorize("hasRole('ADMIN')")
    public PermissionsResponse permissions(@PathVariable Long id) {
        return permissionService.get(id);
    }

    @Operation(summary = "Gérer les permissions d'un outil")
    @ApiResponse(responseCode = "200", description = "Permissions enregistrées")
    @ApiResponse(responseCode = "400", description = "Données invalides", content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = "Outil, politique ou agent introuvable", content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @PostMapping("/api/tools/{id}/permissions")
    @PreAuthorize("hasRole('ADMIN')")
    public PermissionsResponse savePermissions(@PathVariable Long id, @Valid @RequestBody PermissionsRequest request) {
        return permissionService.save(id, request);
    }

    @Operation(summary = "Vérifier un droit : cet agent a-t-il le droit d'utiliser cet outil ?")
    @ApiResponse(responseCode = "200", description = "authorized = true ou false, avec le motif")
    @ApiResponse(responseCode = "400", description = "Agent ou outil non précisé", content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "503", description = "M1 ne répond pas", content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @PostMapping({"/api/tools/authorize", "/tools/authorize"})
    public AuthorizeResponse authorize(@Valid @RequestBody AuthorizeRequest request) {
        return permissionService.authorize(request);
    }

    @Operation(summary = "Exécuter un outil MCP (appelé par M1, après vérification de l'utilisateur et des droits de l'agent)")
    @ApiResponse(responseCode = "200", description = "Résultat de l'outil")
    @ApiResponse(responseCode = "400", description = "Agent non précisé", content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = "Outil introuvable", content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "502", description = "Serveur MCP injoignable", content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "503", description = "M1 ne répond pas", content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @PostMapping("/api/tools/{id}/execute")
    public ExecuteResponse execute(@PathVariable Long id, @Valid @RequestBody ExecuteRequest request) {
        return executionService.execute(id, request);
    }
}
