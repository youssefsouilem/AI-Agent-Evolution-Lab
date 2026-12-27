package tn.esprit.evolutionlab.m5.service;

import tn.esprit.evolutionlab.m5.domain.BestConfiguration;
import tn.esprit.evolutionlab.m5.security.StudyTokens;
import tn.esprit.evolutionlab.m5.security.TokenProvider;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import tn.esprit.evolutionlab.m5.client.EngineClient;
import tn.esprit.evolutionlab.m5.client.M1Client;
import tn.esprit.evolutionlab.m5.client.M4Client;
import tn.esprit.evolutionlab.m5.config.M5Properties;
import tn.esprit.evolutionlab.m5.domain.Enums.StudyStatus;
import tn.esprit.evolutionlab.m5.domain.Study;
import tn.esprit.evolutionlab.m5.domain.Trial;
import tn.esprit.evolutionlab.m5.repo.BestConfigurationRepository;
import tn.esprit.evolutionlab.m5.repo.StudyRepository;
import tn.esprit.evolutionlab.m5.repo.TrialRepository;
import tn.esprit.evolutionlab.m5.security.CurrentUser;
import tn.esprit.evolutionlab.m5.web.ApiException;
import tn.esprit.evolutionlab.m5.web.StudyRequest;

import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

import static tn.esprit.evolutionlab.m5.domain.Enums.StudyStatus.*;

/** Règles métier : créer, lire, modifier, arrêter, relancer, supprimer, appliquer. Applique l'isolation des comptes. */
@Service
public class StudyService {
    private static final Set<StudyStatus> ACTIVE = EnumSet.of(PENDING, RUNNING);
    private static final Set<StudyStatus> DELETABLE = EnumSet.of(COMPLETED, FAILED, CANCELLED);

    private final StudyRepository studies;
    private final TrialRepository trials;
    private final BestConfigurationRepository bests;
    private final M1Client m1;
    private final M4Client m4;
    private final EngineClient engine;
    private final StudyValidator validator;
    private final BestService bestService;
    private final OutboxService outbox;
    private final TransactionTemplate tx;
    private final M5Properties props;
    private final ObjectMapper json;
    private final StudyTokens studyTokens;
    private final TokenProvider tokens;

    public StudyService(StudyRepository studies, TrialRepository trials, BestConfigurationRepository bests, M1Client m1, M4Client m4,
                        EngineClient engine, StudyValidator validator, BestService bestService, OutboxService outbox,
                        TransactionTemplate tx, M5Properties props, ObjectMapper json,
                        StudyTokens studyTokens, TokenProvider tokens) {
        this.studyTokens = studyTokens;
        this.tokens = tokens;
        this.studies = studies;
        this.trials = trials;
        this.bests = bests;
        this.m1 = m1;
        this.m4 = m4;
        this.engine = engine;
        this.validator = validator;
        this.bestService = bestService;
        this.outbox = outbox;
        this.tx = tx;
        this.props = props;
        this.json = json;
    }

    // ---------------------------------------------------------------- lecture

    /** ISOLATION : une étude d'un autre utilisateur est "introuvable" (404, jamais 403). L'admin voit tout. */
    public Study find(long id, CurrentUser u) {
        Study s = studies.findById(id).orElseThrow(() -> ApiException.notFound("Cette optimisation est introuvable."));
        if (!u.admin() && !u.id().equals(s.ownerId)) throw ApiException.notFound("Cette optimisation est introuvable.");
        return s;
    }

    public Map<String, Object> view(Study s, CurrentUser u) {
        return StudyView.of(s, trials.findByStudyIdOrderByNumberAsc(s.id), u.admin(), props.mlflowUrl(), json);
    }

    public Map<String, Object> get(long id, CurrentUser u) { return view(find(id, u), u); }

    public Map<String, Object> list(CurrentUser u, String status, String q, boolean mine, boolean needsAttention, int page, int size) {
        StudyStatus st = null;
        if (status != null && !status.isBlank()) {
            try { st = StudyStatus.valueOf(status.toUpperCase()); } catch (IllegalArgumentException e) { throw ApiException.invalid(Map.of("status", "Statut inconnu.")); }
        }
        final StudyStatus fStatus = st;
        final boolean ownOnly = !u.admin() || mine;
        Specification<Study> spec = (root, query, cb) -> {
            List<Predicate> p = new ArrayList<>();
            if (ownOnly) p.add(cb.equal(root.get("ownerId"), u.id()));
            if (fStatus != null) p.add(cb.equal(root.get("status"), fStatus));
            if (q != null && !q.isBlank()) {
                String like = "%" + q.trim().toLowerCase() + "%";
                p.add(cb.or(cb.like(cb.lower(root.get("name")), like), cb.like(cb.lower(root.get("ownerName")), like),
                        cb.like(cb.lower(root.get("agentName")), like)));
            }
            if (needsAttention) p.add(cb.or(cb.equal(root.get("status"), FAILED), cb.isNotNull(root.get("lastApplyError"))));
            return cb.and(p.toArray(new Predicate[0]));
        };
        int safeSize = Math.min(Math.max(size, 1), 200);
        Page<Study> res = studies.findAll(spec, PageRequest.of(Math.max(page, 0), safeSize, Sort.by(Sort.Direction.DESC, "id")));
        Map<Long, List<Trial>> byStudy = res.getContent().isEmpty() ? Map.of()
                : trials.findByStudyIdIn(res.getContent().stream().map(s -> s.id).toList()).stream().collect(Collectors.groupingBy(t -> t.studyId));
        List<Map<String, Object>> content = res.getContent().stream()
                .map(s -> StudyView.of(s, byStudy.getOrDefault(s.id, List.of()), u.admin(), props.mlflowUrl(), json)).toList();
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("content", content);
        out.put("page", res.getNumber());
        out.put("size", res.getSize());
        out.put("totalElements", res.getTotalElements());
        return out;
    }

    public Map<String, Object> trials(long id, CurrentUser u, int page, int size) {
        find(id, u);
        Page<Trial> res = trials.findByStudyIdOrderByNumberDesc(id, PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 200)));
        List<Map<String, Object>> content = res.getContent().stream().map(t -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("number", t.number);
            m.put("params", t.params);
            m.put("rawScores", t.rawScores);
            m.put("score", t.score);
            m.put("adjustedScore", t.adjustedScore);
            m.put("safetyScore", t.safetyScore);
            m.put("avgTokens", t.avgTokens);
            m.put("avgLatencyMs", t.avgLatencyMs);
            m.put("status", t.status);
            return m;
        }).toList();
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("content", content);
        out.put("page", res.getNumber());
        out.put("size", res.getSize());
        out.put("totalElements", res.getTotalElements());
        return out;
    }

    public Map<String, Object> best(long id, CurrentUser u) {
        Study s = find(id, u);
        if (s.status != COMPLETED && s.status != CANCELLED) throw ApiException.conflict("Les résultats ne sont pas encore disponibles.");
        BestConfiguration b = bests.findById(id).orElseThrow(() -> ApiException.conflict("Aucun résultat à afficher : aucun essai n'a abouti."));
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("trialNumber", b.trialNumber);
        m.put("score", b.score);
        m.put("safetyScore", b.safetyScore);
        m.put("baselineScore", b.baselineScore);
        m.put("validatedScore", b.validatedScore);
        m.put("baselineValidatedScore", b.baselineValidatedScore);
        m.put("validatedStdDev", b.validatedStdDev);
        m.put("validatedOn", b.validatedScore == null ? null : "VALIDATION_SPLIT");
        m.put("significant", b.significant);
        m.put("params", b.params);
        m.put("appliedToM1", b.appliedToM1);
        m.put("appliedVersionId", b.appliedVersionId);
        m.put("activated", b.activated);
        return m;
    }

    public List<Map<String, Object>> importance(long id, CurrentUser u) {
        find(id, u);
        BestConfiguration b = bests.findById(id).orElse(null);
        if (b != null && b.importance != null) return b.importance;
        return engine.importance(id);   // étude en cours : calcul à la demande (409 si < 10 essais)
    }

    // ---------------------------------------------------------------- création et modification

    public List<Map<String, Object>> parameters(long agentId, long versionId) { return m1.catalog(agentId, versionId); }

    public Map<String, Object> create(StudyRequest r, CurrentUser u) {
        if (r.agentId() == null || r.baseVersionId() == null || r.benchmarkId() == null) {
            Map<String, String> f = new LinkedHashMap<>();
            if (r.agentId() == null) f.put("agentId", "Choisissez un agent.");
            if (r.baseVersionId() == null) f.put("baseVersionId", "Choisissez une version de départ.");
            if (r.benchmarkId() == null) f.put("benchmarkId", "Choisissez un jeu de tests.");
            throw ApiException.invalid(f);
        }
        List<Map<String, Object>> catalog = m1.catalog(r.agentId(), r.baseVersionId());         // 404 / 503
        M4Client.BenchmarkRef bench = m4.benchmark(r.benchmarkId());                               // 404 / 503
        if (!bench.ready()) throw ApiException.conflict("Ce jeu de tests n'est pas encore prêt.");
        String agentName = m1.agents().stream().filter(a -> a.id() == r.agentId()).map(M1Client.AgentRef::name).findFirst()
                .orElseThrow(() -> ApiException.notFound("Agent introuvable."));
        StudyValidator.Clean c = validator.validate(r, catalog);

        if (studies.existsByOwnerIdAndAgentIdAndStatusIn(u.id(), r.agentId(), ACTIVE)) {
            throw ApiException.conflict("Vous avez déjà une optimisation active pour cet agent.");
        }
        Map<String, Object> base = new LinkedHashMap<>();
        catalog.forEach(p -> base.put(String.valueOf(p.get("name")), p.get("current")));
        Map<String, Object> fixed = new LinkedHashMap<>(base);
        fixed.keySet().removeAll(c.searchSpace().keySet());

        Study s = new Study();
        s.ownerId = u.id();
        s.ownerName = u.name();
        s.agentId = r.agentId();
        s.agentName = agentName;
        s.baseVersionId = r.baseVersionId();
        s.benchmarkId = r.benchmarkId();
        s.benchmarkName = bench.name();
        s.benchmarkVersion = bench.version();
        s.baseParams = base;
        s.fixedParams = fixed;
        s.optunaVersion = "4.5.0";
        copyConfig(s, c);
        s = studies.save(s);
        studyTokens.remember(s.id, tokens.bearer());          // jeton de l'utilisateur, pour les tests en arrière-plan
        Map<String, Object> event = new LinkedHashMap<>();
        event.put("studyId", s.id);
        event.put("name", s.name);
        event.put("agentId", s.agentId);
        event.put("benchmarkId", s.benchmarkId);
        event.put("userId", u.id());
        outbox.add("OPTIMIZATION_CREATED", event);
        return Map.of("id", s.id, "status", s.status);
    }

    /** Modification de la configuration : seulement tant que l'étude est PENDING (verrou sur la ligne). */
    public Map<String, Object> update(long id, StudyRequest r, CurrentUser u) {
        Study visible = find(id, u);
        List<Map<String, Object>> catalog = m1.catalog(visible.agentId, visible.baseVersionId);
        StudyValidator.Clean c = validator.validate(r, catalog);
        if (r.benchmarkId() != null && !r.benchmarkId().equals(visible.benchmarkId)) m4.benchmark(r.benchmarkId());
        return tx.execute(status -> {
            Study s = studies.lockById(id).orElseThrow(() -> ApiException.notFound("Cette optimisation est introuvable."));
            if (s.status != PENDING) throw ApiException.conflict("Cette étude a déjà démarré. Seul son nom peut encore être changé.");
            if (r.benchmarkId() != null && !r.benchmarkId().equals(s.benchmarkId)) {
                M4Client.BenchmarkRef b = m4.benchmark(r.benchmarkId());
                if (!b.ready()) throw ApiException.conflict("Ce jeu de tests n'est pas encore prêt.");
                s.benchmarkId = b.id();
                s.benchmarkName = b.name();
                s.benchmarkVersion = b.version();
            }
            Map<String, Object> fixed = new LinkedHashMap<>(s.baseParams);
            fixed.keySet().removeAll(c.searchSpace().keySet());
            s.fixedParams = fixed;
            copyConfig(s, c);
            studies.save(s);
            studyTokens.remember(s.id, tokens.bearer());
            return Map.<String, Object>of("id", s.id, "status", s.status);
        });
    }

    private void copyConfig(Study s, StudyValidator.Clean c) {
        s.name = c.name();
        s.maxTrials = c.maxTrials();
        s.objective = c.objective();
        s.repeatsPerTrial = c.repeats();
        s.minSafetyScore = c.minSafety();
        s.earlyStopMode = c.stopMode();
        s.earlyStopPatience = c.patience();
        s.maxDurationMinutes = c.maxMinutes();
        s.maxTotalTokens = c.maxTokens();
        s.sampler = c.sampler();
        s.seed = c.seed();
        s.searchSpace = c.searchSpace();
    }

    public Map<String, Object> rename(long id, String name, CurrentUser u) {
        find(id, u);
        String n = name == null ? "" : name.trim();
        if (n.isEmpty() || n.length() > 80) throw ApiException.invalid(Map.of("name", "Donnez un nom à cette étude (80 caractères maximum)."));
        studies.updateName(id, n);
        return Map.of("id", id, "name", n);
    }

    // ---------------------------------------------------------------- actions

    public Map<String, Object> cancel(long id, CurrentUser u) {
        Study s = find(id, u);
        if (studies.transition(id, ACTIVE, CANCELLED, "CANCELLED", null, Instant.now()) != 1) {
            throw ApiException.conflict("Cette étude n'est pas en cours.");
        }
        m4.cancelRuns(id);                            // M4 arrête aussi la manche en cours (DELETE)
        trials.failRunning(id);
        Study fresh = studies.findById(id).orElse(s);
        bestService.compute(fresh, false);            // on garde le meilleur résultat, sans confirmation finale
        outbox.add("OPTIMIZATION_CANCELLED", Map.of("studyId", id));
        return Map.of("id", id, "status", CANCELLED);
    }

    public Map<String, Object> restart(long id, CurrentUser u) {
        find(id, u);
        if (studies.restart(id) != 1) throw ApiException.conflict("Seule une étude en échec peut être relancée.");
        studyTokens.remember(id, tokens.bearer());
        return Map.of("id", id, "status", PENDING);
    }

    public void delete(long id, CurrentUser u) {
        Study s = find(id, u);
        if (!DELETABLE.contains(s.status)) throw ApiException.conflict("Cette étude est en cours : arrêtez-la d'abord.");
        tx.executeWithoutResult(st -> {
            bests.deleteByStudyId(id);
            trials.deleteByStudyId(id);
            studies.deleteById(id);
        });
        engine.delete(id);
    }

    /** Applique la meilleure configuration : crée une version dans M1 (non activée par défaut). Idempotent. */
    public Map<String, Object> apply(long id, boolean activate, CurrentUser u) {
        Study s = find(id, u);
        if (s.status != COMPLETED) throw ApiException.conflict("Cette optimisation n'est pas terminée.");
        BestConfiguration b = bests.findById(id).orElseThrow(() -> ApiException.conflict("Aucun résultat à appliquer."));
        try {
            if (!b.appliedToM1) {
                long versionId = m1.createVersion(s.agentId, s.baseVersionId, s.id, b.params);
                b.appliedToM1 = true;
                b.appliedVersionId = versionId;
                b.appliedAt = Instant.now();
                bests.save(b);
                outbox.add("OPTIMIZATION_APPLIED", Map.of("studyId", id, "versionId", versionId, "activated", false, "userId", u.id()));
            }
            if (activate && !b.activated) {
                m1.activate(s.agentId, b.appliedVersionId);
                b.activated = true;
                bests.save(b);
                outbox.add("OPTIMIZATION_APPLIED", Map.of("studyId", id, "versionId", b.appliedVersionId, "activated", true, "userId", u.id()));
            }
        } catch (ApiException e) {
            if (e.status().value() == 503) studies.updateApplyError(id, "Agent injoignable");
            throw e;
        }
        studies.updateApplyError(id, null);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("versionId", b.appliedVersionId);
        m.put("appliedToM1", b.appliedToM1);
        m.put("activated", b.activated);
        return m;
    }

    // ---------------------------------------------------------------- admin

    public Map<String, Object> stats() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("total", studies.count());
        m.put("running", studies.countByStatus(RUNNING));
        m.put("pending", studies.countByStatus(PENDING));
        m.put("failed", studies.countByStatus(FAILED));
        m.put("completed", studies.countByStatus(COMPLETED));
        m.put("cancelled", studies.countByStatus(CANCELLED));
        return m;
    }
}
