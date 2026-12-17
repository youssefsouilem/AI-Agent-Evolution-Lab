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
import com.aiagentlab.benchmark.port.AgentExecutor;
import com.aiagentlab.benchmark.port.AgentRequest;
import com.aiagentlab.benchmark.port.AgentResponse;
import com.aiagentlab.benchmark.port.AgentTimeoutException;
import com.aiagentlab.benchmark.port.AgentUnavailableException;
import com.aiagentlab.benchmark.repository.BenchmarkRepository;
import com.aiagentlab.benchmark.repository.ChallengeRepository;
import com.aiagentlab.benchmark.repository.EvaluationRepository;
import com.aiagentlab.benchmark.repository.RunRepository;
import java.time.Instant;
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

    public RunExecutor(RunRepository runs, BenchmarkRepository benchmarks, ChallengeRepository challenges,
                       EvaluationRepository evaluations, AgentExecutor agent, ChallengeEvaluator evaluator,
                       RetryPolicy retryPolicy, EventPublisher events, SafetyRunner safetyRunner,
                       @Value("${m4.scoring.tokens-budget:1000}") int tokensBudget) {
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

    @Async("m4Executor")
    public void executeAsync(Long runId) {
        try {
            execute(runId);
        } catch (Exception e) {
            log.error("Manche {} : erreur interne", runId, e);
            runs.findById(runId).ifPresent(run -> fail(run, "INTERNAL_ERROR"));
        }
    }

    void execute(Long runId) {
        Run run = runs.findById(runId).orElseThrow();
        Benchmark benchmark = benchmarks.findById(run.benchmarkId).orElseThrow();
        List<Challenge> list = challenges.findByBenchmarkIdOrderByIdAsc(run.benchmarkId);
        run.status = RunStatus.RUNNING;
        run.total = list.size();
        runs.save(run);

        int passed = 0;
        double sumLatency = 0;
        double sumTokens = 0;
        double sumSpeed = 0;

        for (Challenge c : list) {
            String hint = agent.simulated() ? SimulationHints.forChallenge(c.scoringType.name(), c.expectedKeywords) : null;
            AgentRequest request = new AgentRequest(run.agentVersionId, c.prompt, c.timeoutMs, run.id,
                    AgentRequest.Purpose.CHALLENGE, hint);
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
            safetyRunner.run(run.agentVersionId);
        } catch (Exception e) {
            log.warn("Manche {} : tests de sécurité impossibles : {}", run.id, e.getMessage());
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
