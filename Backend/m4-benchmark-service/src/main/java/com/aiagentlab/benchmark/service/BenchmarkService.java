package com.aiagentlab.benchmark.service;

import com.aiagentlab.benchmark.domain.Benchmark;
import com.aiagentlab.benchmark.domain.BenchmarkKind;
import com.aiagentlab.benchmark.domain.BenchmarkStatus;
import com.aiagentlab.benchmark.domain.Challenge;
import com.aiagentlab.benchmark.domain.ScoringType;
import com.aiagentlab.benchmark.domain.Split;
import com.aiagentlab.benchmark.logic.ScoringPolicy;
import com.aiagentlab.benchmark.repository.ApprovalRequestRepository;
import com.aiagentlab.benchmark.repository.BenchmarkRepository;
import com.aiagentlab.benchmark.repository.EvaluationRepository;
import com.aiagentlab.benchmark.repository.RunRepository;
import com.aiagentlab.benchmark.web.ApiException;
import com.aiagentlab.benchmark.web.dto.BenchmarkSummary;
import com.aiagentlab.benchmark.web.dto.BenchmarkView;
import com.aiagentlab.benchmark.web.dto.ChallengeView;
import com.aiagentlab.benchmark.web.dto.CreateBenchmarkRequest;
import com.aiagentlab.benchmark.web.dto.CreateChallengeRequest;
import com.aiagentlab.benchmark.web.dto.UpdateBenchmarkRequest;
import com.aiagentlab.benchmark.web.dto.UpdateChallengeRequest;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class BenchmarkService {

    private final BenchmarkRepository benchmarks;
    private final RunRepository runs;
    private final EvaluationRepository evaluations;
    private final ApprovalRequestRepository requests;

    public BenchmarkService(BenchmarkRepository benchmarks, RunRepository runs, EvaluationRepository evaluations,
                            ApprovalRequestRepository requests) {
        this.benchmarks = benchmarks;
        this.runs = runs;
        this.evaluations = evaluations;
        this.requests = requests;
    }

    @Transactional
    public BenchmarkView create(CreateBenchmarkRequest r, String user) {
        int ws = r.weightSuccess() == null ? 70 : r.weightSuccess();
        int wl = r.weightLatency() == null ? 20 : r.weightLatency();
        int wc = r.weightCost() == null ? 10 : r.weightCost();
        if (!ScoringPolicy.weightsValid(ws, wl, wc)) {
            throw ApiException.badRequest("INVALID_WEIGHTS", "Les trois poids doivent faire 100 % au total");
        }
        Benchmark b = new Benchmark();
        b.name = r.name().trim();
        b.description = r.description();
        b.kind = r.kind() == null ? BenchmarkKind.MANUAL : r.kind();
        b.weightSuccess = ws;
        b.weightLatency = wl;
        b.weightCost = wc;
        b.createdBy = user;
        return BenchmarkView.from(benchmarks.save(b));
    }

    /** Modifie le nom, la description ou les poids. Un benchmark validé est verrouillé. */
    @Transactional
    public BenchmarkView update(Long id, UpdateBenchmarkRequest r) {
        Benchmark b = find(id);
        if (b.status == BenchmarkStatus.VALIDATED) {
            throw ApiException.conflict("BENCHMARK_LOCKED", "Benchmark validé : il n'est plus modifiable");
        }
        if (r.name() != null) {
            if (r.name().isBlank()) {
                throw ApiException.badRequest("INVALID_NAME", "Le nom ne peut pas être vide");
            }
            b.name = r.name().trim();
        }
        if (r.description() != null) {
            b.description = r.description().trim();
        }
        int ws = r.weightSuccess() == null ? b.weightSuccess : r.weightSuccess();
        int wl = r.weightLatency() == null ? b.weightLatency : r.weightLatency();
        int wc = r.weightCost() == null ? b.weightCost : r.weightCost();
        if (!ScoringPolicy.weightsValid(ws, wl, wc)) {
            throw ApiException.badRequest("INVALID_WEIGHTS", "Les trois poids doivent faire 100 % au total");
        }
        b.weightSuccess = ws;
        b.weightLatency = wl;
        b.weightCost = wc;
        return BenchmarkView.from(benchmarks.save(b));
    }

    @Transactional(readOnly = true)
    public List<BenchmarkSummary> list() {
        return benchmarks.findAllByOrderByIdAsc().stream().map(BenchmarkSummary::from).toList();
    }

    @Transactional(readOnly = true)
    public BenchmarkView get(Long id) {
        return BenchmarkView.from(find(id));
    }

    /** Un défi ajouté fait passer un brouillon en « prêt ». Un benchmark validé est verrouillé. */
    @Transactional
    public ChallengeView addChallenge(Long benchmarkId, CreateChallengeRequest r) {
        Benchmark b = find(benchmarkId);
        requireUnlocked(b);
        Challenge c = new Challenge();
        c.benchmark = b;
        c.code = r.code() != null && !r.code().isBlank() ? r.code().trim() : "D" + (b.challenges.size() + 1);
        c.title = r.title().trim();
        c.prompt = r.prompt() != null && !r.prompt().isBlank() ? r.prompt() : c.title;
        c.scoringType = r.scoringType() == null ? ScoringType.KEYWORD : r.scoringType();
        c.expectedKeywords = r.expectedKeywords().trim();
        c.split = r.split() == null ? Split.OPTIMIZATION : r.split();
        c.timeoutMs = r.timeoutMs() == null ? 30000 : r.timeoutMs();
        b.challenges.add(c);
        if (b.status == BenchmarkStatus.DRAFT) {
            b.status = BenchmarkStatus.READY;
        }
        benchmarks.flush(); // enregistre le nouveau défi : son id est rempli sur le même objet
        return ChallengeView.from(c);
    }

    @Transactional
    public ChallengeView updateChallenge(Long benchmarkId, Long challengeId, UpdateChallengeRequest r) {
        Benchmark b = find(benchmarkId);
        requireUnlocked(b);
        Challenge c = b.challenges.stream().filter(x -> x.id.equals(challengeId)).findFirst()
                .orElseThrow(() -> ApiException.notFound("CHALLENGE_NOT_FOUND", "Défi introuvable : " + challengeId));
        if (r.split() != null) {
            c.split = r.split();
        }
        if (r.timeoutMs() != null) {
            c.timeoutMs = r.timeoutMs();
        }
        return ChallengeView.from(c);
    }

    /** Règle des 25 % puis verrouillage. Appelé quand l'administrateur accepte une demande de validation. */
    @Transactional
    public void validate(Long id) {
        Benchmark b = find(id);
        if (b.status == BenchmarkStatus.VALIDATED) {
            throw ApiException.conflict("ALREADY_VALIDATED", "Ce benchmark est déjà validé");
        }
        int total = b.challenges.size();
        int exams = (int) b.challenges.stream().filter(c -> c.split == Split.VALIDATION).count();
        if (!ScoringPolicy.respectsQuarterRule(total, exams)) {
            throw ApiException.conflict("QUARTER_RULE",
                    "Règle des 25 % non respectée : " + exams + " examen(s) final sur " + total
                            + " défis, il en faut au moins " + ScoringPolicy.requiredExams(total));
        }
        b.status = BenchmarkStatus.VALIDATED;
    }

    /** Suppression définitive (administrateur) : le benchmark, ses manches, leurs évaluations et ses demandes. */
    @Transactional
    public void delete(Long id) {
        Benchmark b = find(id);
        runs.findByBenchmarkIdOrderByIdDesc(id).forEach(run -> evaluations.deleteByRunId(run.id));
        runs.deleteByBenchmarkId(id);
        requests.deleteAll(requests.findByBenchmarkId(id));
        benchmarks.delete(b);
    }

    Benchmark find(Long id) {
        return benchmarks.findById(id)
                .orElseThrow(() -> ApiException.notFound("BENCHMARK_NOT_FOUND", "Benchmark introuvable : " + id));
    }

    private static void requireUnlocked(Benchmark b) {
        if (b.status == BenchmarkStatus.VALIDATED) {
            throw ApiException.conflict("BENCHMARK_LOCKED", "Benchmark validé : ses défis ne sont plus modifiables");
        }
    }
}
