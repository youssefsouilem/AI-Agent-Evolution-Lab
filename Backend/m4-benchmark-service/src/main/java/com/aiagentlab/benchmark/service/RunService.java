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
import com.aiagentlab.benchmark.web.dto.StartRunRequest;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.Map;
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
    private final ObjectMapper mapper;

    public RunService(RunRepository runs, BenchmarkRepository benchmarks, ChallengeRepository challenges,
                      EvaluationRepository evaluations, RunExecutor executor, ObjectMapper mapper) {
        this.mapper = mapper;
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

    /**
     * Manche demandée par M5 : on garde l'agent, les réglages de l'essai (params), le split et le jeton.
     * Plusieurs essais de M5 peuvent tester la même version : pas de blocage RUN_IN_PROGRESS dans ce cas.
     */
    public RunView start(StartRunRequest body, Long agentVersionId, String user, String authorization) {
        if (body.studyId() == null && body.agentId() == null && (body.params() == null || body.params().isEmpty())) {
            return start(body.benchmarkId(), agentVersionId, user, null);   // manche classique de M4
        }
        Run run = prepare(body.benchmarkId(), agentVersionId, user, null, false);
        run.agentId = body.agentId();
        run.paramsJson = toJson(body.params());
        run.split = body.split();
        run.studyId = body.studyId();
        run.trialNumber = body.trialNumber();
        run = runs.save(run);
        executor.rememberToken(run.id, authorization);
        executor.executeAsync(run.id);
        return RunView.from(runs.findById(run.id).orElse(run));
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
        Run run = prepare(benchmarkId, agentVersionId, user, retryOf, true);
        if (retryOf != null) {
            // La relance garde les informations de M5 (agent, réglages, split).
            Run previous = require(retryOf);
            run.agentId = previous.agentId;
            run.paramsJson = previous.paramsJson;
            run.split = previous.split;
            run.studyId = previous.studyId;
            run.trialNumber = previous.trialNumber;
        }
        run = runs.save(run);
        if (retryOf != null) {
            Run old = require(retryOf);
            old.retriedByRunId = run.id;
            runs.save(old);
        }
        executor.executeAsync(run.id);
        return RunView.from(runs.findById(run.id).orElse(run));
    }

    /** Vérifie le benchmark et prépare la manche (pas encore enregistrée). */
    private Run prepare(Long benchmarkId, Long agentVersionId, String user, Long retryOf, boolean blockIfRunning) {
        if (!benchmarks.existsById(benchmarkId)) {
            throw ApiException.notFound("BENCHMARK_NOT_FOUND", "Benchmark introuvable : " + benchmarkId);
        }
        long total = challenges.countByBenchmarkId(benchmarkId);
        if (total == 0) {
            throw ApiException.conflict("NO_CHALLENGES", "Ce benchmark n'a aucun défi : ajoutez-en avant de lancer une manche");
        }
        if (blockIfRunning && runs.existsByAgentVersionIdAndStatusIn(agentVersionId, ACTIVE)) {
            throw ApiException.conflict("RUN_IN_PROGRESS", "Une manche est déjà en cours pour cette version d'agent");
        }
        Run run = new Run();
        run.benchmarkId = benchmarkId;
        run.agentVersionId = agentVersionId;
        run.total = (int) total;
        run.createdBy = user;
        run.ownerId = com.aiagentlab.benchmark.security.CurrentUser.subject();
        run.retryOfRunId = retryOf;
        return run;
    }

    private String toJson(Map<String, Object> params) {
        if (params == null || params.isEmpty()) return null;
        try {
            return mapper.writeValueAsString(params);
        } catch (Exception e) {
            throw ApiException.badRequest("INVALID_PARAMS", "Réglages illisibles");
        }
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

    /**
     * Suppression d'une manche. Une manche en cours est ANNULÉE : M4 arrête de poser les défis à M1,
     * puis la supprime ; ensuite GET /api/benchmarks/runs/{runId} répond 404 (contrat avec M5).
     */
    @Transactional
    public void delete(Long runId) {
        Run run = require(runId);
        if (ACTIVE.contains(run.status)) {
            executor.cancel(runId);
            return;
        }
        evaluations.deleteByRunId(runId);
        runs.delete(run);
    }

    private Run require(Long runId) {
        return runs.findById(runId)
                .orElseThrow(() -> ApiException.notFound("RUN_NOT_FOUND", "Manche introuvable : " + runId));
    }
}
