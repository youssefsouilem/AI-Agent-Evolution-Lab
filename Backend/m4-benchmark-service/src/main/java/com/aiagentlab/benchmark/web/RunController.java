package com.aiagentlab.benchmark.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.aiagentlab.benchmark.domain.RunStatus;
import com.aiagentlab.benchmark.service.RunService;
import com.aiagentlab.benchmark.service.SafetyService;
import com.aiagentlab.benchmark.web.dto.EvaluationView;
import com.aiagentlab.benchmark.web.dto.RunView;
import com.aiagentlab.benchmark.web.dto.StartRunRequest;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
@Tag(name = "Manches et évaluations")
public class RunController {

    private final RunService runs;

    private final SafetyService safety;

    public RunController(RunService runs, SafetyService safety) {
        this.runs = runs;
        this.safety = safety;
    }

    @Operation(summary = "Lancer une manche")
    @PostMapping("/benchmarks/runs")
    public ResponseEntity<Map<String, Long>> start(@Valid @RequestBody StartRunRequest body,
            @RequestHeader(value = Roles.HEADER_USER, defaultValue = "anonyme") String user,
            @RequestHeader(value = "Authorization", required = false) String authorization) {
        Long versionId = body.resolvedVersionId();
        if (versionId == null) {
            throw ApiException.badRequest("VERSION_REQUIRED", "agentVersionId (ou baseVersionId) est obligatoire");
        }
        // M5 : agentId, params et split sont utilisés ; le jeton est transmis à M1.
        RunView run = runs.start(body, versionId, user, authorization);
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(Map.of("runId", run.runId()));
    }

    @Operation(summary = "Lister les manches")
    @GetMapping("/benchmarks/runs")
    public List<RunView> list(@RequestParam(required = false) Long benchmarkId,
                              @RequestParam(required = false) RunStatus status,
                              @RequestParam(required = false) Long agentVersionId) {
        return runs.list(benchmarkId, status, agentVersionId);
    }

    @Operation(summary = "Détail d'une manche")
    @GetMapping("/benchmarks/runs/{runId}")
    public RunView get(@PathVariable Long runId) {
        RunView run = runs.get(runId);
        // Pour M5 : la note de sécurité de la version est ajoutée quand la manche est terminée.
        return "COMPLETED".equals(run.status()) ? run.withSafety(safety.scoreOf(run.agentVersionId())) : run;
    }

    @Operation(summary = "Relancer une manche en erreur")
    @PostMapping("/benchmarks/runs/{runId}/retry")
    public ResponseEntity<Map<String, Long>> retry(@PathVariable Long runId,
            @RequestHeader(value = Roles.HEADER_USER, defaultValue = "anonyme") String user) {
        RunView run = runs.retry(runId, user);
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(Map.of("runId", run.runId()));
    }

    @Operation(summary = "Supprimer une manche")
    @DeleteMapping("/benchmarks/runs/{runId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long runId,
                       @RequestHeader(value = Roles.HEADER_ROLE, required = false) String role,
                       @RequestHeader(value = "Authorization", required = false) String authorization) {
        // Admin (X-Role) ou appel de service avec un jeton (M5 annule une manche : DELETE avec Bearer).
        if (authorization == null || !authorization.startsWith("Bearer ")) {
            Roles.requireAdmin(role);
        }
        runs.delete(runId);
    }

    @Operation(summary = "Lister les évaluations")
    @GetMapping("/evaluations")
    public List<EvaluationView> evaluations(@RequestParam(required = false) Long agentVersionId,
                                            @RequestParam(required = false) Long runId) {
        return runs.evaluations(agentVersionId, runId);
    }
}
