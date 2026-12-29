package tn.esprit.mission.controller;

import java.util.List;
import java.net.URI;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import tn.esprit.mission.entity.MissionExecution;
import tn.esprit.mission.dto.*;
import tn.esprit.mission.mapper.*;
import tn.esprit.mission.service.MissionExecutionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;

@RestController
@RequestMapping("/api")
public class MissionExecutionController {

    private final MissionExecutionService service;
    private final tn.esprit.mission.service.PublicationService publication;

    public MissionExecutionController(MissionExecutionService service, tn.esprit.mission.service.PublicationService publication) {
        this.publication = publication;
        this.service = service;
    }

    @PostMapping("/missions/{missionId}/execute")
    @Operation(summary = "Démarrer une exécution en arrière-plan", description = "Retourne l'exécution acceptée. Consulter GET /api/executions/{executionId} pour suivre son état ; 202 ne signifie pas que l'exécution est terminée.")
    @ApiResponse(responseCode = "202", description = "Exécution acceptée", useReturnTypeSchema = true)
    public ResponseEntity<MissionExecutionResponse> create(@PathVariable Long missionId) {
        MissionExecution execution = service.create(missionId);
        return ResponseEntity.accepted()
            .location(URI.create("/api/executions/" + execution.getId()))
            .body(MissionExecutionMapper.toResponse(execution));
    }

    public record ResumeRequest(@jakarta.validation.constraints.NotNull Boolean approved) {}

    @PostMapping("/executions/{executionId}/resume")
    @Operation(summary = "Reprendre une exécution suspendue", description = "Nécessite une exécution PAUSED. Une exécution terminée est refusée avec 409.")
    @ApiResponse(responseCode = "202", description = "Reprise acceptée", useReturnTypeSchema = true)
    public ResponseEntity<MissionExecutionResponse> resume(@PathVariable Long executionId,
        @jakarta.validation.Valid @RequestBody ResumeRequest request) {
        return ResponseEntity.accepted().body(MissionExecutionMapper.toResponse(service.resume(executionId, request.approved())));
    }

    @PostMapping("/executions/{executionId}/evaluate")
    public MissionExecutionResponse evaluate(@PathVariable Long executionId) {
        service.get(executionId);
        return MissionExecutionMapper.toResponse(publication.evaluate(executionId));
    }

    @GetMapping("/executions/{executionId}/attempts")
    public List<MissionStepAttemptResponse> attempts(@PathVariable Long executionId) {
        return service.attempts(executionId).stream().map(MissionStepAttemptMapper::toResponse).toList();
    }

    @GetMapping("/executions/{executionId}/steps")
    public List<MissionStepExecutionResponse> steps(@PathVariable Long executionId) {
        return service.steps(executionId).stream().map(MissionStepExecutionMapper::toResponse).toList();
    }

    @GetMapping("/missions/{missionId}/executions")
    public List<MissionExecutionResponse> list(@PathVariable Long missionId) {
        return service.list(missionId).stream().map(MissionExecutionMapper::toResponse).toList();
    }

    @GetMapping("/executions/{executionId}")
    public MissionExecutionResponse get(@PathVariable Long executionId) {
        return MissionExecutionMapper.toResponse(service.get(executionId));
    }
}
