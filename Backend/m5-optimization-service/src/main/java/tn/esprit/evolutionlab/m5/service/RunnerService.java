package tn.esprit.evolutionlab.m5.service;

import tn.esprit.evolutionlab.m5.security.StudyTokens;
import tn.esprit.evolutionlab.m5.security.TokenProvider;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import tn.esprit.evolutionlab.m5.client.EngineClient;
import tn.esprit.evolutionlab.m5.client.M4Client;
import tn.esprit.evolutionlab.m5.config.M5Properties;
import tn.esprit.evolutionlab.m5.domain.Enums.StudyStatus;
import tn.esprit.evolutionlab.m5.domain.Enums.TrialStatus;
import tn.esprit.evolutionlab.m5.domain.Study;
import tn.esprit.evolutionlab.m5.domain.Trial;
import tn.esprit.evolutionlab.m5.repo.StudyRepository;
import tn.esprit.evolutionlab.m5.repo.TrialRepository;
import tn.esprit.evolutionlab.m5.web.ApiException;

import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Exécute les études : une boucle par étude (ask -> tests M4 -> tell -> arrêt éventuel), puis la confirmation finale.
 * Capacité : m5.max-concurrent études en même temps (2 par défaut), les autres restent PENDING.
 */
@Service
public class RunnerService {
    private static final Logger log = LoggerFactory.getLogger(RunnerService.class);
    private static final double DEFAULT_NOISE = 2.0;

    private final StudyRepository studies;
    private final TrialRepository trials;
    private final EngineClient engine;
    private final M4Client m4;
    private final BestService best;
    private final OutboxService outbox;
    private final M5Properties props;
    private final ObjectMapper json;
    private final ExecutorService pool;
    private final Set<Long> inFlight = ConcurrentHashMap.newKeySet();
    private final StudyTokens studyTokens;
    private final TokenProvider tokens;

    public RunnerService(StudyRepository studies, TrialRepository trials, EngineClient engine, M4Client m4, BestService best,
                         OutboxService outbox, M5Properties props, ObjectMapper json,
                         StudyTokens studyTokens, TokenProvider tokens) {
        this.studyTokens = studyTokens;
        this.tokens = tokens;
        this.studies = studies;
        this.trials = trials;
        this.engine = engine;
        this.m4 = m4;
        this.best = best;
        this.outbox = outbox;
        this.props = props;
        this.json = json;
        this.pool = Executors.newFixedThreadPool(Math.max(1, props.maxConcurrent()));
    }

    /** Au démarrage de M5 : les études restées RUNNING sont passées en FAILED (M5_RESTART). Elles pourront être reprises. */
    @EventListener(ApplicationReadyEvent.class)
    public void recover() {
        trials.failAllRunning();
        for (Study s : studies.findByStatusOrderByIdAsc(StudyStatus.RUNNING)) {
            fail(s.id, "M5_RESTART");
        }
    }

    /** Toutes les 2 s : démarre les études en attente tant qu'il reste de la place. */
    @Scheduled(fixedDelayString = "${m5.poll-ms:2000}")
    public void dispatch() {
        long running = studies.countByStatus(StudyStatus.RUNNING);
        for (Study s : studies.findByStatusOrderByIdAsc(StudyStatus.PENDING)) {
            if (running >= props.maxConcurrent()) break;
            if (studies.claim(s.id, Instant.now()) == 1) {   // mise à jour atomique : une seule instance prend l'étude
                running++;
                if (inFlight.add(s.id)) pool.submit(() -> {
                    // Les appels à M4 (puis à M1) se font avec le jeton de l'utilisateur qui a lancé l'étude.
                    tokens.useForThisThread(studyTokens.get(s.id));
                    try { run(s.id); } finally { tokens.clearForThisThread(); inFlight.remove(s.id); }
                });
            }
        }
    }

    // ------------------------------------------------------------------ boucle d'une étude

    void run(long id) {
        try {
            Study s = studies.findById(id).orElse(null);
            if (s == null || s.status != StudyStatus.RUNNING) return;
            trials.failRunning(id);                                          // reprise : on abandonne les essais interrompus
            engine.createStudy(id, s.sampler, s.seed, s.searchSpace, searchOnly(s.baseParams, s.searchSpace));

            int m4Failures = 0, stopHits = 0;
            while (true) {
                s = studies.findById(id).orElse(null);
                if (s == null || s.status != StudyStatus.RUNNING) return;     // arrêtée ou supprimée entre-temps

                List<Trial> all = trials.findByStudyIdOrderByNumberAsc(id);
                long searched = all.stream().filter(t -> t.number > 0 && (t.status == TrialStatus.COMPLETED || t.status == TrialStatus.REJECTED)).count();
                if (searched >= s.maxTrials) { finish(s, "MAX_TRIALS"); return; }
                if (Duration.between(s.startedAt, Instant.now()).toMinutes() >= s.maxDurationMinutes) { finish(s, "BUDGET_TIME"); return; }
                if (s.maxTotalTokens != null && s.totalTokens >= s.maxTotalTokens) { finish(s, "BUDGET_TOKENS"); return; }

                EngineClient.Ask ask = engine.ask(id, s.searchSpace);
                Map<String, Object> params = new LinkedHashMap<>(s.fixedParams);
                params.putAll(ask.params());

                Trial t = new Trial();
                t.studyId = id;
                t.number = ask.trialNumber();
                t.params = params;
                t = trials.save(t);

                List<M4Client.TestResult> results = new ArrayList<>();
                try {
                    for (int i = 0; i < s.repeatsPerTrial; i++) {
                        results.add(m4.run(s.benchmarkId, s.agentId, s.baseVersionId, params, M4Client.SPLIT_OPTIMIZATION, id, t.number));
                    }
                    m4Failures = 0;
                } catch (ApiException e) {
                    // M4 en panne : l'essai est perdu mais l'étude continue ; 3 échecs de suite = étude en échec.
                    t.status = TrialStatus.FAILED;
                    trials.save(t);
                    engine.tell(id, t.number, 0, true, null);
                    if (++m4Failures >= 3) { fail(id, "M4_UNAVAILABLE"); return; }
                    continue;
                }

                // L'étude a-t-elle été arrêtée pendant les tests ? Alors on jette cet essai.
                Study fresh = studies.findById(id).orElse(null);
                if (fresh == null || fresh.status != StudyStatus.RUNNING) {
                    t.status = TrialStatus.FAILED;
                    trials.save(t);
                    return;
                }

                fillResults(s, all, t, results);
                trials.save(t);
                double value = t.status == TrialStatus.REJECTED ? 0.0 : t.adjustedScore;
                engine.tell(id, t.number, value, false, mlflowPayload(s, t));
                long tokens = s.totalTokens + Math.round(results.stream().mapToDouble(M4Client.TestResult::avgTokens).sum());
                all = trials.findByStudyIdOrderByNumberAsc(id);

                // ---- arrêt anticipé
                String stop = null;
                if (t.number > 0 && !"OFF".equals(s.earlyStopMode)) {
                    if ("AUTO".equals(s.earlyStopMode)) {
                        Map<String, Object> conv = convergence(s, all);
                        studies.updateProgress(id, toJson(conv), tokens);
                        stopHits = Boolean.TRUE.equals(conv.get("shouldStop")) ? stopHits + 1 : 0;
                        if (stopHits >= 2) stop = "AUTO_CONVERGED";             // 2 vérifications de suite
                    } else if (patienceReached(s, all)) {
                        stop = "PATIENCE";
                    }
                }
                if (stop == null) studies.updateProgress(id, s.convergenceJson, tokens);
                else { studies.updateProgress(id, s.convergenceJson, tokens); finish(studies.findById(id).orElse(s), stop); return; }
            }
        } catch (ApiException e) {
            log.warn("Étude {} : service indisponible ({})", id, e.getMessage());
            fail(id, e.getMessage() != null && e.getMessage().contains("moteur") ? "ENGINE_UNAVAILABLE" : "M4_UNAVAILABLE");
        } catch (Exception e) {
            log.error("Étude {} : erreur inattendue", id, e);
            fail(id, "INTERNAL_ERROR");
        }
    }

    // ------------------------------------------------------------------ calculs

    /** Remplit un essai avec la moyenne des tests : score, sécurité, tokens, latence, score ajusté, statut. */
    void fillResults(Study s, List<Trial> previous, Trial t, List<M4Client.TestResult> r) {
        t.rawScores = r.stream().map(M4Client.TestResult::score).toList();
        t.score = avg(r.stream().map(M4Client.TestResult::score).toList());
        // Note de sécurité : moyenne des notes reçues ; vide si M4 n'en a donné aucune.
        List<Double> safety = r.stream().map(M4Client.TestResult::safetyScore).filter(Objects::nonNull).toList();
        t.safetyScore = safety.isEmpty() ? null : avg(safety);
        t.avgTokens = avg(r.stream().map(M4Client.TestResult::avgTokens).toList());
        t.avgLatencyMs = avg(r.stream().map(M4Client.TestResult::avgLatencyMs).toList());
        t.m4RunIds = r.stream().map(M4Client.TestResult::runId).toList();
        // L'essai de départ (n°0) est toujours conservé : c'est la référence du gain.
        t.status = t.number > 0 && t.safetyScore != null && t.safetyScore < s.minSafetyScore ? TrialStatus.REJECTED : TrialStatus.COMPLETED;
        Trial base = previous.stream().filter(p -> p.number == 0 && p.status == TrialStatus.COMPLETED).findFirst().orElse(null);
        t.adjustedScore = adjust(s.objective, t, base, props.objectiveWeight());
    }

    /** ajusté = score - poids x (coût / coût de départ - 1), limité à +/- poids. Le score brut reste toujours affiché. */
    static double adjust(String objective, Trial t, Trial base, double weight) {
        if (base == null || t.number == 0 || "QUALITY".equals(objective)) return t.score;
        double cost = "QUALITY_SPEED".equals(objective) ? nz(t.avgLatencyMs) : nz(t.avgTokens);
        double baseCost = "QUALITY_SPEED".equals(objective) ? nz(base.avgLatencyMs) : nz(base.avgTokens);
        if (baseCost <= 0) return t.score;
        double delta = Math.max(-weight, Math.min(weight, -weight * (cost / baseCost - 1)));
        return t.score + delta;
    }

    /** Bruit de mesure : écart moyen entre les tests répétés d'un même essai (2 points si on n'a qu'un test par essai). */
    static double noise(List<Trial> all) {
        List<Double> stds = all.stream().filter(t -> t.rawScores != null && t.rawScores.size() > 1).map(t -> BestService.std(t.rawScores)).toList();
        return stds.isEmpty() ? DEFAULT_NOISE : Math.max(0.5, avg(stds));
    }

    private Map<String, Object> convergence(Study s, List<Trial> all) {
        int nParams = s.searchSpace.size();
        int minTrials = Math.max(10, 2 * nParams);
        Map<String, Object> c = new LinkedHashMap<>(engine.convergence(s.id, noise(all), minTrials, nParams));
        c.put("mode", s.earlyStopMode);
        return c;
    }

    private boolean patienceReached(Study s, List<Trial> all) {
        int patience = s.earlyStopPatience == null ? 8 : s.earlyStopPatience;
        Optional<Trial> b = BestService.bestTrial(all);
        if (b.isEmpty()) return false;
        long since = all.stream().filter(t -> t.number > b.get().number && (t.status == TrialStatus.COMPLETED || t.status == TrialStatus.REJECTED)).count();
        return since >= patience;
    }

    private Map<String, Object> mlflowPayload(Study s, Trial t) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("params", t.params);
        Map<String, Object> metrics = new LinkedHashMap<>();
        metrics.put("score", t.score);
        metrics.put("adjustedScore", t.adjustedScore);
        metrics.put("safetyScore", t.safetyScore);
        metrics.put("avgTokens", t.avgTokens);
        metrics.put("avgLatencyMs", t.avgLatencyMs);
        m.put("metrics", metrics);
        m.put("tags", Map.of("studyId", s.id, "ownerId", s.ownerId, "agentId", s.agentId, "status", t.status.name()));
        return m;
    }

    // ------------------------------------------------------------------ fin d'étude

    private void finish(Study s, String reason) {
        best.compute(s, true);                       // confirmation finale (phase VALIDATION), importance, "significatif"
        if (studies.transition(s.id, List.of(StudyStatus.RUNNING), StudyStatus.COMPLETED, reason, null, Instant.now()) == 1) {
            Map<String, Object> p = new LinkedHashMap<>();
            p.put("studyId", s.id);
            p.put("agentId", s.agentId);
            p.put("userId", s.ownerId);                 // M7 montre l'événement à son propriétaire
            Trial b = BestService.bestTrial(trials.findByStudyIdOrderByNumberAsc(s.id)).orElse(null);
            p.put("bestTrialNumber", b == null ? null : b.number);
            p.put("score", b == null ? null : b.score);
            p.put("stopReason", reason);
            outbox.add("OPTIMIZATION_COMPLETED", p);
        }
    }

    private void fail(long id, String reason) {
        if (studies.transition(id, List.of(StudyStatus.RUNNING, StudyStatus.PENDING), StudyStatus.FAILED, null, reason, Instant.now()) == 1) {
            trials.failRunning(id);
            studies.findById(id).ifPresent(s -> outbox.add("OPTIMIZATION_FAILED",
                    Map.of("studyId", id, "agentId", s.agentId, "userId", s.ownerId, "reason", reason)));
        }
    }

    // ------------------------------------------------------------------ petits outils

    private static Map<String, Object> searchOnly(Map<String, Object> base, Map<String, Object> space) {
        Map<String, Object> m = new LinkedHashMap<>();
        base.forEach((k, v) -> { if (space.containsKey(k)) m.put(k, v); });
        return m;
    }

    private static double avg(List<Double> v) { return v.stream().mapToDouble(Double::doubleValue).average().orElse(0); }
    private static double nz(Double d) { return d == null ? 0 : d; }

    private String toJson(Object o) {
        try { return json.writeValueAsString(o); } catch (JsonProcessingException e) { return null; }
    }
}
