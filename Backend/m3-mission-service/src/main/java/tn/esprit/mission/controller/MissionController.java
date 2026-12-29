package tn.esprit.mission.controller;

import jakarta.validation.Valid;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import java.net.URI;
import org.springframework.data.domain.*;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import tn.esprit.mission.dto.MissionRequest;
import tn.esprit.mission.dto.MissionResponse;
import tn.esprit.mission.service.MissionService;

@RestController
@RequestMapping("/api/missions")
@Tag(name = "Missions", description = "Gestion des missions et de leurs objectifs")
public class MissionController {

    private final MissionService service;
    private final tn.esprit.mission.service.WorkflowGenerationService generation;

    public MissionController(MissionService service, tn.esprit.mission.service.WorkflowGenerationService generation) {
        this.generation = generation;
        this.service = service;
    }

    public record GenerateRequest(@jakarta.validation.constraints.NotBlank @jakarta.validation.constraints.Size(max = 4000) String instruction) {}

    @PostMapping("/{id}/generate")
    @Operation(summary = "Generer un workflow avec les agents disponibles")
    @ApiResponse(responseCode = "200", description = "Workflow genere")
    @ApiResponse(responseCode = "400", description = "Demande invalide", content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = "Mission introuvable", content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "502", description = "Moteur IA indisponible ou reponse invalide", content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    public tn.esprit.mission.dto.WorkflowRequest generate(@Parameter(description = "Identifiant de mission", example = "1") @PathVariable Long id, @Valid @RequestBody GenerateRequest request) {
        return generation.generate(id, request.instruction());
    }

    @PostMapping
    @Operation(summary = "Creer une mission")
    @ApiResponse(responseCode = "201", description = "Mission creee")
    @ApiResponse(responseCode = "400", description = "Donnees invalides", content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    public ResponseEntity<MissionResponse> create(
        @Valid @RequestBody MissionRequest request
    ) {
        MissionResponse created = service.create(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
            .path("/{id}").buildAndExpand(created.getId()).toUri();
        return ResponseEntity.created(location).body(created);
    }

    @GetMapping
    @Operation(summary = "Lister les missions avec recherche et pagination")
    @ApiResponse(responseCode = "200", description = "Page de missions")
    @ApiResponse(responseCode = "400", description = "Pagination invalide", content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    public Page<MissionResponse> findAll(
        @RequestParam(defaultValue = "") String search,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "10") int size
    ) {
        if (
            page < 0 || size < 1 || size > 100
        ) throw new IllegalArgumentException("Pagination invalide");
        return service.list(
            search,
            PageRequest.of(page, size, Sort.by("createdAt").descending())
        );
    }

    @GetMapping("/{id}")
    @Operation(summary = "Consulter une mission par identifiant")
    @ApiResponse(responseCode = "200", description = "Mission trouvee")
    @ApiResponse(responseCode = "404", description = "Mission introuvable", content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    public MissionResponse findById(@Parameter(description = "Identifiant de mission", example = "1") @PathVariable Long id) {
        return service.findById(id);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Modifier une mission")
    @ApiResponse(responseCode = "200", description = "Mission modifiee")
    @ApiResponse(responseCode = "400", description = "Donnees invalides", content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = "Mission introuvable", content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    public MissionResponse update(
        @Parameter(description = "Identifiant de mission", example = "1") @PathVariable Long id,
        @Valid @RequestBody MissionRequest request
    ) {
        return service.update(id, request);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Supprimer une mission")
    @ApiResponse(responseCode = "204", description = "Mission supprimee")
    @ApiResponse(responseCode = "409", description = "Mission avec executions : suppression refusee", content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = "Mission introuvable", content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    public ResponseEntity<Void> delete(@Parameter(description = "Identifiant de mission", example = "1") @PathVariable Long id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/duplicate")
    @Operation(summary = "Dupliquer une mission et son workflow")
    @ApiResponse(responseCode = "201", description = "Copie creee")
    @ApiResponse(responseCode = "404", description = "Mission introuvable", content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    public ResponseEntity<MissionResponse> duplicate(@Parameter(description = "Identifiant de mission", example = "1") @PathVariable Long id) {
        MissionResponse created = service.duplicate(id);
        URI location = ServletUriComponentsBuilder.fromCurrentContextPath()
            .path("/api/missions/{id}").buildAndExpand(created.getId()).toUri();
        return ResponseEntity.created(location).body(created);
    }
}
