package tn.esprit.evolutionlab.m5.client;

import io.swagger.v3.oas.annotations.media.Schema;

import java.text.Normalizer;
import java.util.List;
import java.util.Map;

/** Ce que M5 demande à M4 (benchmarks). M5 ne calcule aucun score lui-même. */
public interface M4Client {
    /** Valeurs de "split" du contrat M4. */
    String SPLIT_OPTIMIZATION = "OPTIMIZATION";
    String SPLIT_VALIDATION = "VALIDATION";

    record BenchmarkRef(@Schema(example = "2") long id, @Schema(example = "Questions clients") String name,
                        @Schema(example = "1.0") String version, @Schema(example = "Prêt") String status) {
        /** Un benchmark "Brouillon" ne peut pas servir à une optimisation (M4 répondrait 409). */
        public boolean ready() {
            if (status == null) return true;
            String s = Normalizer.normalize(status, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase();
            return !(s.contains("brouillon") || s.contains("draft"));
        }
    }

    /** safetyScore peut être vide (null) : M4 n'a pas pu faire les tests de sécurité. */
    record TestResult(String runId, double score, Double safetyScore, double avgTokens, double avgLatencyMs) {}

    List<BenchmarkRef> benchmarks();
    BenchmarkRef benchmark(long id);   // 404 si inconnu

    /**
     * Lance une manche du benchmark avec ces réglages et attend le résultat.
     * split = OPTIMIZATION ou VALIDATION ; studyId et trialNumber permettent à M4 de relier la manche à l'essai.
     */
    TestResult run(long benchmarkId, long agentId, long baseVersionId, Map<String, Object> params, String split,
                   long studyId, int trialNumber);

    /** Arrête chez M4 la manche en cours de cette étude (bouton "Annuler"). Sans effet si aucune manche n'est en cours. */
    default void cancelRuns(long studyId) {}

    boolean ping();
}
