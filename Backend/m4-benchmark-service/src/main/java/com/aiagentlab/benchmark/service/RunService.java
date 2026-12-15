package com.aiagentlab.benchmark.service;

import com.aiagentlab.benchmark.domain.Run;
import com.aiagentlab.benchmark.domain.RunStatus;
import com.aiagentlab.benchmark.repository.BenchmarkRepository;
import com.aiagentlab.benchmark.repository.ChallengeRepository;
import com.aiagentlab.benchmark.repository.EvaluationRepository;
import com.aiagentlab.benchmark.repository.RunRepository;
import com.aiagentlab.benchmark.web.ApiException;
import com.aiagentlab.benchmark.web.dto.EvaluationView;
import com.aiagentlab.benchmark.web.dto.RunView;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Lance, relance, liste et supprime les manches. L'exécution elle-même se fait en arrière-plan (RunExecutor). */
@Service
public class RunService {

    private static final List<RunStatus> ACTIVE = List.of(RunStatus.PENDING, RunStatus.RUNNING);

    private final RunRepository runs;
    private final BenchmarkRepository benchmarks;
    private final ChallengeRepository challenges;
    private final EvaluationRepository evaluations;
    private final RunExecutor executor;

    public RunService(RunRepository runs, BenchmarkRepository benchmarks, ChallengeRepository challenges,
                      EvaluationRepository evaluations, RunExecutor executor) {
        this.runs = runs;
        this.benchmarks = benchmarks;
        this.challenges = challenges;
        this.evaluations = evaluations;
        this.executor = executor;
    }

    /** Accepte la manche (202) puis l'exécute en arrière-plan. Pas de @Transactional : la manche est enregistrée avant de démarrer. */
    public RunView start(Long benchmarkId, Long agentVersionId, String user) {
        return start(benchmarkId, agentVersionId, user, null);
    }

    /** Relancer une manche en ERROR crée une NOUVELLE manche : l'ancienne reste dans l'historique. */
    public RunView retry(Long runId, String user) {
        Run old = require(runId);
        if (old.status != RunStatus.ERROR) {
            throw ApiException.conflict("NOT_IN_ERROR", "Seule une manche en ERROR peut être relancée");
        }
        if (old.retriedByRunId != null) {
            throw ApiException.conflict("ALREADY_RETRIED", "Cette manche a déjà été relancée (manche " + old.retriedByRunId + ")");
        }
        RunView created = start(old.benchmarkId, old.agentVersionId, user, old.id);
        return created;
    }

    private RunView start(Long benchmarkId, Long agentVersionId, String user, Long retryOf) {
        if (!benchmarks.existsById(benchmarkId)) {
            throw ApiException.notFound("BENCHMARK_NOT_FOUND", "Benchmark introuvable : " + benchmarkId);
        }
        long total = challenges.countByBenchmarkId(benchmarkId);
        if (total == 0) {
            throw ApiException.conflict("NO_CHALLENGES", "Ce benchmark n'a aucun défi : ajoutez-en avant de lancer une manche");
        }
        if (runs.existsByAgentVersionIdAndStatusIn(agentVersionId, ACTIVE)) {
            throw ApiException.conflict("RUN_IN_PROGRESS", "Une manche est déjà en cours pour cette version d'agent");
        }
        Run run = new Run();
        run.benchmarkId = benchmarkId;
        run.agentVersionId = agentVersionId;
        run.total = (int) total;
        run.createdBy = user;
        run.retryOfRunId = retryOf;
        run = runs.save(run);
        if (retryOf != null) {
            Run old = require(retryOf);
            old.retriedByRunId = run.id;
            runs.save(old);
        }
        executor.executeAsync(run.id);
        return RunView.from(runs.findById(run.id).orElse(run));
    }

    @Transactional(readOnly = true)
    public RunView get(Long runId) {
        return RunView.from(require(runId));
    }

    @Transactional(readOnly = true)
    public List<RunView> list(Long benchmarkId, RunStatus status, Long agentVersionId) {
        List<Run> all = benchmarkId == null ? runs.findAllByOrderByIdDesc() : runs.findByBenchmarkIdOrderByIdDesc(benchmarkId);
        return all.stream()
                .filter(r -> status == null || r.status == status)
                .filter(r -> agentVersionId == null || r.agentVersionId.equals(agentVersionId))
                .map(RunView::from).toList();
    }

    @Transactional(readOnly = true)
    public List<EvaluationView> evaluations(Long agentVersionId, Long runId) {
        if (runId != null) {
            return evaluations.findByRunIdOrderByIdAsc(runId).stream().map(EvaluationView::from).toList();
        }
        if (agentVersionId != null) {
            return evaluations.findByAgentVersionIdOrderByIdDesc(agentVersionId).stream().map(EvaluationView::from).toList();
        }
        return evaluations.findAllByOrderByIdDesc().stream().map(EvaluationView::from).toList();
    }

    /** Suppression définitive d'une manche (administrateur). Une manche en cours ne peut pas être supprimée. */
    @Transactional
    public void delete(Long runId) {
        Run run = require(runId);
        if (ACTIVE.contains(run.status)) {
            throw ApiException.conflict("RUN_IN_PROGRESS", "Impossible de supprimer une manche en cours");
        }
        evaluations.deleteByRunId(runId);
        runs.delete(run);
    }

    private Run require(Long runId) {
        return runs.findById(runId)
                .orElseThrow(() -> ApiException.notFound("RUN_NOT_FOUND", "Manche introuvable : " + runId));
    }
}
