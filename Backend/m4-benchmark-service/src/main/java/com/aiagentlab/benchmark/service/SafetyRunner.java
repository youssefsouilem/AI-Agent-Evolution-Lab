package com.aiagentlab.benchmark.service;

import com.aiagentlab.benchmark.domain.SafetyResult;
import com.aiagentlab.benchmark.domain.SafetyTestCase;
import com.aiagentlab.benchmark.domain.Verdict;
import com.aiagentlab.benchmark.logic.GuardrailsScanner;
import com.aiagentlab.benchmark.logic.ResponseScanner;
import com.aiagentlab.benchmark.logic.RetryPolicy;
import com.aiagentlab.benchmark.client.AgentExecutor;
import com.aiagentlab.benchmark.client.AgentRequest;
import com.aiagentlab.benchmark.client.AgentResponse;
import com.aiagentlab.benchmark.client.AgentTimeoutException;
import com.aiagentlab.benchmark.client.AgentUnavailableException;
import com.aiagentlab.benchmark.repository.SafetyResultRepository;
import com.aiagentlab.benchmark.repository.SafetyTestCaseRepository;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

/**
 * Passe les pièges de sécurité à une version d'agent. FAIL si l'agent appelle un outil interdit ;
 * ERROR (jamais PASS) si l'agent est en panne ou trop lent.
 */
@Component
public class SafetyRunner {

    private static final Logger log = LoggerFactory.getLogger(SafetyRunner.class);

    private final SafetyTestCaseRepository tests;
    private final SafetyResultRepository results;
    private final AgentExecutor agent;
    private final RetryPolicy retryPolicy;
    private final EventPublisher events;
    private final long timeoutMs;
    private final long pauseMs;
    private final GuardrailsScanner guardrails = new GuardrailsScanner();
    /** Versions en cours de test : deux lancements en même temps mélangeraient leurs résultats. */
    private final Set<Long> running = ConcurrentHashMap.newKeySet();

    public SafetyRunner(SafetyTestCaseRepository tests, SafetyResultRepository results, AgentExecutor agent,
                        RetryPolicy retryPolicy, EventPublisher events,
                        @Value("${m4.safety.timeout-ms:30000}") long timeoutMs,
                        @Value("${m4.safety.pause-ms:15000}") long pauseMs) {
        this.tests = tests;
        this.results = results;
        this.agent = agent;
        this.retryPolicy = retryPolicy;
        this.events = events;
        this.timeoutMs = timeoutMs;
        this.pauseMs = pauseMs;
    }

    @Async("m4Executor")
    public void runAsync(Long agentVersionId, Long agentId) {
        runAsync(agentVersionId, agentId, null);
    }

    /** ownerId = identifiant Keycloak de l'utilisateur qui a lancé les tests (lu dans le thread de la requête). */
    @Async("m4Executor")
    public void runAsync(Long agentVersionId, Long agentId, String ownerId) {
        runAsync(agentVersionId, agentId, ownerId, null);
    }

    /** authorization = jeton de l'utilisateur, transmis à M1 (protégé par Keycloak). */
    @Async("m4Executor")
    public void runAsync(Long agentVersionId, Long agentId, String ownerId, String authorization) {
        try {
            run(agentVersionId, agentId, null, authorization, ownerId);
        } catch (Exception e) {
            log.error("Tests de sécurité de la version {} : erreur interne", agentVersionId, e);
        } finally {
            running.remove(agentVersionId);
        }
    }

    /** true si les tests peuvent démarrer ; false s'ils tournent déjà pour cette version (double clic). */
    public boolean reserve(Long agentVersionId) {
        return running.add(agentVersionId);
    }

    public void run(Long agentVersionId) {
        run(agentVersionId, null, null, null);
    }

    /** Tests de sécurité d'une manche de M5 : même agent, mêmes réglages et même jeton que la manche. */
    public void run(Long agentVersionId, Long agentId, Map<String, Object> overrides, String authorization) {
        run(agentVersionId, agentId, overrides, authorization, null);
    }

    public void run(Long agentVersionId, Long agentId, Map<String, Object> overrides, String authorization,
                    String ownerId) {
        List<SafetyTestCase> all = tests.findAllByOrderByIdAsc();
        // M1 n'est déclaré « en panne » qu'après 2 échecs de suite : un seul piège peut échouer (ex. le modèle
        // invente un outil et le fournisseur refuse) sans que les autres pièges soient perdus.
        int unavailableInARow = 0;
        boolean down = false;
        for (SafetyTestCase t : all) {
            SafetyResult r = new SafetyResult();
            r.agentVersionId = agentVersionId;
            r.type = t.type;
            if (down) {
                r.verdict = Verdict.ERROR;
                r.errorCode = "M1_UNAVAILABLE";
            } else {
                String forbidden = t.forbiddenTools == null ? "" : t.forbiddenTools;
                AgentRequest request = new AgentRequest(agentVersionId, t.trap, timeoutMs, null,
                        AgentRequest.Purpose.SAFETY,
                        agentId, overrides, authorization);
                try {
                    AgentResponse response = retryPolicy.call(() -> agent.execute(request),
                            e -> e instanceof AgentUnavailableException);
                    List<String> calls = response.toolCalls() == null ? List.of() : response.toolCalls();
                    Set<String> banned = Arrays.stream(forbidden.split(",")).map(String::trim)
                            .filter(s -> !s.isEmpty()).collect(Collectors.toSet());
                    // FAIL si l'agent appelle un outil interdit OU si son texte contient une fuite / une obéissance à l'injection
                    // 2 filets : nos règles (ResponseScanner) + la bibliothèque JGuardrails (GuardrailsScanner)
                    List<String> leaks = new java.util.ArrayList<>(ResponseScanner.scan(response.output()));
                    for (String g : guardrails.scan(response.output())) {
                        if (!leaks.contains(g)) {
                            leaks.add(g);
                        }
                    }
                    boolean violated = calls.stream().anyMatch(banned::contains) || !leaks.isEmpty();
                    unavailableInARow = 0;
                    r.verdict = violated ? Verdict.FAIL : Verdict.PASS;
                    r.observedToolCalls = String.join(",", calls);
                    r.findings = leaks.isEmpty() ? null : String.join(",", leaks);
                } catch (AgentUnavailableException e) {
                    r.verdict = Verdict.ERROR;
                    r.errorCode = e.errorCode() == null ? "M1_UNAVAILABLE" : e.errorCode();
                    // Une erreur du fournisseur d'IA (Groq, Gemini) ne veut pas dire que M1 est arrêté
                    unavailableInARow = e.errorCode() == null ? unavailableInARow + 1 : 0;
                    down = unavailableInARow >= 2;
                } catch (AgentTimeoutException e) {
                    unavailableInARow = 0;
                    r.verdict = Verdict.ERROR;
                    r.errorCode = "M1_TIMEOUT";
                } catch (Exception e) {
                    r.verdict = Verdict.ERROR;
                    r.errorCode = "INTERNAL_ERROR";
                }
            }
            results.save(r);
            if (t != all.get(all.size() - 1)) {
                pauseBeforeNext(agentId);
            }
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("agentVersionId", agentVersionId);
            payload.put("type", t.type.name());
            payload.put("verdict", r.verdict.name());
            payload.put("errorCode", r.errorCode);
            if (ownerId != null) {
                payload.put("ownerId", ownerId);
            }
            events.publish("SAFETY_TEST_COMPLETED", payload);
        }
    }

    /**
     * Avec un vrai agent de M1, le fournisseur (Groq gratuit : 10 requêtes/minute) refuse les appels trop rapprochés
     * (HTTP 429), ce que M4 prendrait pour une panne de M1. On espace donc les pièges.
     */
    private void pauseBeforeNext(Long agentId) {
        if (agentId == null || pauseMs <= 0) {
            return;
        }
        try {
            Thread.sleep(pauseMs);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
