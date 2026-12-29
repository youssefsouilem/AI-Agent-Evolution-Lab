package com.esprit.microservice.mcpsecurity.controller;

import com.esprit.microservice.mcpsecurity.dto.Dtos.PolitiqueRequest;
import com.esprit.microservice.mcpsecurity.dto.Dtos.PolitiqueResponse;
import com.esprit.microservice.mcpsecurity.service.PolitiqueService;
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
@RequestMapping("/api/policies")
@Tag(name = "Politiques d'accès", description = "Règles générales d'utilisation des outils (administrateur)")
@ApiResponse(responseCode = "401", description = "Jeton absent ou invalide", content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
@ApiResponse(responseCode = "403", description = "Réservé à l'administrateur", content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
@PreAuthorize("hasRole('ADMIN')")
public class PolicyController {

    private final PolitiqueService service;

    public PolicyController(PolitiqueService service) {
        this.service = service;
    }

    @Operation(summary = "Lister les politiques d'accès")
    @ApiResponse(responseCode = "200", description = "Liste des politiques")
    @GetMapping
    public List<PolitiqueResponse> list() {
        return service.list();
    }

    @Operation(summary = "Créer une politique d'accès")
    @ApiResponse(responseCode = "201", description = "Politique créée")
    @ApiResponse(responseCode = "400", description = "Données invalides", content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "409", description = "Nom déjà utilisé", content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PolitiqueResponse create(@Valid @RequestBody PolitiqueRequest request) {
        return service.create(request);
    }

    @Operation(summary = "Lire une politique d'accès")
    @ApiResponse(responseCode = "200", description = "Politique")
    @ApiResponse(responseCode = "404", description = "Politique introuvable", content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @GetMapping("/{id}")
    public PolitiqueResponse get(@PathVariable Long id) {
        return service.get(id);
    }

    @Operation(summary = "Modifier une politique d'accès (active = false : tous les accès liés sont refusés)")
    @ApiResponse(responseCode = "200", description = "Politique modifiée")
    @ApiResponse(responseCode = "400", description = "Données invalides", content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = "Politique introuvable", content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "409", description = "Nom déjà utilisé", content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @PutMapping("/{id}")
    public PolitiqueResponse update(@PathVariable Long id, @Valid @RequestBody PolitiqueRequest request) {
        return service.update(id, request);
    }

    @Operation(summary = "Supprimer une politique d'accès non utilisée")
    @ApiResponse(responseCode = "204", description = "Politique supprimée")
    @ApiResponse(responseCode = "404", description = "Politique introuvable", content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "409", description = "Politique encore utilisée", content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        service.delete(id);
    }
}
