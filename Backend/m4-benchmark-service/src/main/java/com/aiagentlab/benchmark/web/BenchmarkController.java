package com.aiagentlab.benchmark.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.aiagentlab.benchmark.domain.RequestType;
import com.aiagentlab.benchmark.service.ApprovalService;
import com.aiagentlab.benchmark.service.BenchmarkService;
import com.aiagentlab.benchmark.service.ResultService;
import com.aiagentlab.benchmark.web.dto.BenchmarkSummary;
import com.aiagentlab.benchmark.web.dto.BenchmarkView;
import com.aiagentlab.benchmark.web.dto.ChallengeView;
import com.aiagentlab.benchmark.web.dto.CompareView;
import com.aiagentlab.benchmark.web.dto.CreateApprovalRequest;
import com.aiagentlab.benchmark.web.dto.CreateBenchmarkRequest;
import com.aiagentlab.benchmark.web.dto.CreateChallengeRequest;
import com.aiagentlab.benchmark.web.dto.RequestView;
import com.aiagentlab.benchmark.web.dto.ResultRow;
import com.aiagentlab.benchmark.web.dto.UpdateBenchmarkRequest;
import com.aiagentlab.benchmark.web.dto.UpdateChallengeRequest;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@RestController
@RequestMapping("/api/benchmarks")
@Tag(name = "Benchmarks")
public class BenchmarkController {

    private final BenchmarkService benchmarks;
    private final ResultService results;
    private final ApprovalService approvals;

    public BenchmarkController(BenchmarkService benchmarks, ResultService results, ApprovalService approvals) {
        this.benchmarks = benchmarks;
        this.results = results;
        this.approvals = approvals;
    }

    @Operation(summary = "Créer un benchmark")
    @PostMapping
    public ResponseEntity<BenchmarkView> create(@Valid @RequestBody CreateBenchmarkRequest body,
                                @RequestHeader(value = Roles.HEADER_USER, defaultValue = "anonyme") String user) {
        BenchmarkView created = benchmarks.create(body, user);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}").buildAndExpand(created.id()).toUri();
        return ResponseEntity.created(location).body(created);
    }

    @Operation(summary = "Lister les benchmarks")
    @GetMapping
    public List<BenchmarkSummary> list() {
        return benchmarks.list();
    }

    @Operation(summary = "Détail d'un benchmark")
    @GetMapping("/{id}")
    public BenchmarkView get(@PathVariable Long id) {
        return benchmarks.get(id);
    }

    @Operation(summary = "Modifier un benchmark (nom, description, poids)")
    @PatchMapping("/{id}")
    public BenchmarkView update(@PathVariable Long id, @Valid @RequestBody UpdateBenchmarkRequest body) {
        return benchmarks.update(id, body);
    }

    @Operation(summary = "Ajouter un défi")
    @PostMapping("/{id}/challenges")
    public ResponseEntity<ChallengeView> addChallenge(@PathVariable Long id, @Valid @RequestBody CreateChallengeRequest body) {
        ChallengeView created = benchmarks.addChallenge(id, body);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{challengeId}").buildAndExpand(created.id()).toUri();
        return ResponseEntity.created(location).body(created);
    }

    @Operation(summary = "Modifier un défi")
    @PatchMapping("/{id}/challenges/{challengeId}")
    public ChallengeView updateChallenge(@PathVariable Long id, @PathVariable Long challengeId,
                                         @Valid @RequestBody UpdateChallengeRequest body) {
        return benchmarks.updateChallenge(id, challengeId, body);
    }

    @Operation(summary = "Supprimer un benchmark (Admin)")
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id,
                       @RequestHeader(value = Roles.HEADER_ROLE, required = false) String role) {
        Roles.requireAdmin(role);
        benchmarks.delete(id);
    }

    @Operation(summary = "Classement des versions d'agents")
    @GetMapping("/{id}/results")
    public List<ResultRow> ranking(@PathVariable Long id) {
        return results.ranking(id);
    }

    @Operation(summary = "Comparer deux versions")
    @GetMapping("/{id}/compare")
    public CompareView compare(@PathVariable Long id, @RequestParam Long versionA, @RequestParam Long versionB) {
        return results.compare(id, versionA, versionB);
    }

    /** Un utilisateur demande la validation ou la suppression ; l'administrateur décide ensuite. */
    @Operation(summary = "Demander une validation ou une suppression")
    @PostMapping("/{id}/requests")
    @ResponseStatus(HttpStatus.CREATED)
    public RequestView request(@PathVariable Long id, @Valid @RequestBody CreateApprovalRequest body,
                               @RequestHeader(value = Roles.HEADER_USER, defaultValue = "anonyme") String user) {
        RequestType type = body.type();
        return approvals.create(id, type, user);
    }
}
