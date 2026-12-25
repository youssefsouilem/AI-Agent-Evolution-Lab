package com.aiagentlab.benchmark.service;

import com.aiagentlab.benchmark.domain.Benchmark;
import com.aiagentlab.benchmark.domain.Challenge;
import com.aiagentlab.benchmark.domain.Evaluation;
import com.aiagentlab.benchmark.domain.EvaluationStatus;
import com.aiagentlab.benchmark.domain.Run;
import com.aiagentlab.benchmark.domain.RunStatus;
import com.aiagentlab.benchmark.logic.RetryPolicy;
import com.aiagentlab.benchmark.logic.ScoringPolicy;
import com.aiagentlab.benchmark.logic.SimulationHints;
import com.aiagentlab.benchmark.client.AgentExecutor;
import com.aiagentlab.benchmark.client.AgentRequest;
import com.aiagentlab.benchmark.client.AgentResponse;
import com.aiagentlab.benchmark.client.AgentTimeoutException;
import com.aiagentlab.benchmark.client.AgentUnavailableException;
import com.aiagentlab.benchmark.repository.BenchmarkRepository;
import com.aiagentlab.benchmark.repository.ChallengeRepository;
import com.aiagentlab.benchmark.repository.EvaluationRepository;
import com.aiagentlab.benchmark.repository.RunRepository;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

/**
 * Exécute une manche en arrière-plan : pose chaque défi à l'agent, corrige, enregistre une évaluation par défi,
 * puis calcule le score. Une panne de l'agent donne ERROR (jamais PASSED) après 1 essai + 3 relances.
 */
@Component
public class RunExecutor {

    private static final Logger log = LoggerFactory.getLogger(RunExecutor.class);

    private final RunRepository runs;
    private final BenchmarkRepository benchmarks;
    private final ChallengeRepository challenges;
    private final EvaluationRepository evaluations;
    private final AgentExecutor agent;
    private final ChallengeEvaluator evaluator;
    private final RetryPolicy retryPolicy;
    private final EventPublisher events;
    private final SafetyRunner safetyRunner;
    private final int tokensBudget;
    private final ObjectMapper mapper;
    private final TransactionTemplate tx;
    /** Jeton reçu de M5 pour chaque manche (gardé en mémoire seulement, jamais en base). */
    private final Map<Long, String> tokens = new ConcurrentHashMap<>();
    /** Manches annulées par M5 (DELETE pendant qu'elles tournent). */
    private final Set<Long> cancelled = ConcurrentHashMap.newKeySet();

    public RunExecutor(RunRepository runs, BenchmarkRepository benchmarks, ChallengeRepository challenges,
                       EvaluationRepository evaluations, AgentExecutor agent, ChallengeEvaluator evaluator,
                       RetryPolicy retryPolicy, EventPublisher events, SafetyRunner safetyRunner,
                       @Value("${m4.scoring.tokens-budget:1000}") int tokensBudget,
                       ObjectMapper mapper, PlatformTransactionManager txManager) {
        this.mapper = mapper;
        this.tx = new TransactionTemplate(txManager);
        this.runs = runs;
        this.benchmarks = benchmarks;
        this.challenges = challenges;
        this.evaluations = evaluations;
        this.agent = agent;
        this.evaluator = evaluator;
        this.retryPolicy = retryPolicy;
        this.events = events;
        this.safetyRunner = safetyRunner;
        this.tokensBudget = tokensBudget;
    }

    public void rememberToken(Long runId, String authorization) {
        if (authorization != null && !authorization.isBlank()) {
            tokens.put(runId, authorization);
        }
    }

    /** Demande l'arrêt d'une manche en cours : elle sera supprimée avant le défi suivant. */
    public void cancel(Long runId) {
        cancelled.add(runId);
    }

    @Async("m4Executor")
    public void executeAsync(Long runId) {
        try {
            execute(runId);
        } catch (Exception e) {
            log.error("Manche {} : erreur interne", runId, e);
            runs.findById(runId).ifPresent(run -> fail(run, "INTERNAL_ERROR"));
        } finally {
            tokens.remove(runId);
            cancelled.remove(runId);
        }
    }

    /** Si M5 a annulé la manche : on supprime la manche et ses évaluations (GET répondra 404). */
    private boolean stopIfCancelled(Run run) {
        if (!cancelled.contains(run.id)) {
            return false;
        }
        tx.executeWithoutResult(status -> {
            evaluations.deleteByRunId(run.id);
            runs.deleteById(run.id);
        });
        log.info("Manche {} annulée par M5", run.id);
        return true;
    }

    /** OPTIMIZATION = 3 défis sur 4, VALIDATION = le 4e défi (jamais vu pendant l'optimisation). */
    static List<Challenge> forSplit(List<Challenge> all, String split) {
        if (split == null || all.size() < 4) {
            return all;
        }
        boolean validation = "VALIDATION".equalsIgnoreCase(split);
        List<Challenge> out = new ArrayList<>();
        for (int i = 0; i < all.size(); i++) {
            if ((i % 4 == 3) == validation) {
                out.add(all.get(i));
            }
        }
        return out.isEmpty() ? all : out;
    }

    private Map<String, Object> params(Run run) {
        if (run.paramsJson == null || run.paramsJson.isBlank()) {
            return null;
        }
        try {
            return mapper.readValue(run.paramsJson, new TypeReference<Map<String, Object>>() {});
        } catch (Exception e) {
            log.warn("Manche {} : réglages illisibles, ignorés", run.id);
            return null;
        }
    }

    void execute(Long runId) {
        Run run = runs.findById(runId).orElseThrow();
        Benchmark benchmark = benchmarks.findById(run.benchmarkId).orElseThrow();
        List<Challenge> list = forSplit(challenges.findByBenchmarkIdOrderByIdAsc(run.benchmarkId), run.split);
        Map<String, Object> overrides = params(run);
        String authorization = tokens.get(run.id);
        if (stopIfCancelled(run)) {
            return;
        }
        run.status = RunStatus.RUNNING;
        run.total = list.size();
        runs.save(run);

        int passed = 0;
        double sumLatency = 0;
        double sumTokens = 0;
        double sumSpeed = 0;

        for (Challenge c : list) {
            if (stopIfCancelled(run)) {
                return;
            }
            String hint = agent.simulated() ? SimulationHints.forChallenge(c.scoringType.name(), c.expectedKeywords) : null;
            AgentRequest request = new AgentRequest(run.agentVersionId, c.prompt, c.timeoutMs, run.id,
                    AgentRequest.Purpose.CHALLENGE, hint, run.agentId, overrides, authorization);
            Evaluation ev = new Evaluation();
            ev.runId = run.id;
            ev.challengeId = c.id;
            ev.agentVersionId = run.agentVersionId;
            try {
                AgentResponse response = retryPolicy.call(() -> agent.execute(request),
                        e -> e instanceof AgentUnavailableException);
                boolean ok = evaluator.passes(c, response.output());
                ev.status = ok ? EvaluationStatus.PASSED : EvaluationStatus.FAILED;
                ev.successScore = ok ? 100 : 0;
                ev.latencyMs = response.latencyMs();
                ev.costEstimate = response.tokens();
                if (ok) {
                    passed++;
                }
                sumLatency += response.latencyMs();
                sumTokens += response.tokens();
                sumSpeed += ScoringPolicy.speedScore(response.latencyMs(), c.timeoutMs);
            } catch (AgentUnavailableException e) {
                technicalFailure(run, ev, "M1_UNAVAILABLE", e.getMessage());
                return;
            } catch (AgentTimeoutException e) {
                technicalFailure(run, ev, "M1_TIMEOUT", e.getMessage());
                return;
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                technicalFailure(run, ev, "INTERNAL_ERROR", "Manche interrompue");
                return;
            } catch (Exception e) {
                technicalFailure(run, ev, "INTERNAL_ERROR", e.getMessage());
                return;
            }
            evaluations.save(ev);
            run.progress++;
            runs.save(run);
        }

        int n = list.size();
        double success = n == 0 ? 0 : 100.0 * passed / n;
        double avgLatency = n == 0 ? 0 : sumLatency / n;
        double avgTokens = n == 0 ? 0 : sumTokens / n;
        double speed = n == 0 ? 0 : sumSpeed / n;
        double economy = ScoringPolicy.economyScore(avgTokens, tokensBudget);
        run.successRate = round1(success);
        run.avgLatencyMs = round1(avgLatency);
        run.avgTokens = round1(avgTokens);
        run.speedScore = round1(speed);
        run.economyScore = round1(economy);
        run.score = ScoringPolicy.runScore(benchmark.weightSuccess, benchmark.weightLatency, benchmark.weightCost,
                success, speed, economy);
        // Tests de sécurité de la version à chaque manche (M5 attend la note de sécurité avec le score).
        try {
            safetyRunner.run(run.agentVersionId, run.agentId, overrides, authorization);
        } catch (Exception e) {
            log.warn("Manche {} : tests de sécurité impossibles : {}", run.id, e.getMessage());
        }
        if (stopIfCancelled(run)) {
            return;
        }
        run.status = RunStatus.COMPLETED;
        run.finishedAt = Instant.now();
        runs.save(run);
        publish(run);
    }

    private void technicalFailure(Run run, Evaluation ev, String code, String message) {
        ev.status = EvaluationStatus.ERROR;
        ev.errorCode = code;
        ev.errorMessage = message == null ? null : message.substring(0, Math.min(message.length(), 500));
        evaluations.save(ev);
        fail(run, code);
    }

    private void fail(Run run, String code) {
        run.status = RunStatus.ERROR;
        run.errorCode = code;
        run.finishedAt = Instant.now();
        runs.save(run);
        publish(run);
    }

    private void publish(Run run) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("runId", run.id);
        payload.put("benchmarkId", run.benchmarkId);
        payload.put("agentVersionId", run.agentVersionId);
        payload.put("status", run.status.name());
        payload.put("score", run.score);
        payload.put("errorCode", run.errorCode);
        events.publish("BATTLE_EVALUATED", payload);
    }

    private static double round1(double v) {
        return Math.round(v * 10.0) / 10.0;
    }
}
