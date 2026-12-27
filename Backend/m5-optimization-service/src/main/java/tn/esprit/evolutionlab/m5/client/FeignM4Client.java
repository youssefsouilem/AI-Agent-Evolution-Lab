package tn.esprit.evolutionlab.m5.client;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tn.esprit.evolutionlab.m5.client.dto.BenchmarkDTO;
import tn.esprit.evolutionlab.m5.client.dto.RunCreatedDTO;
import tn.esprit.evolutionlab.m5.client.dto.RunRequest;
import tn.esprit.evolutionlab.m5.client.dto.RunStatusDTO;
import tn.esprit.evolutionlab.m5.client.feign.BenchmarkServiceClient;
import tn.esprit.evolutionlab.m5.web.ApiException;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Vrai M4, appelé avec OpenFeign (BenchmarkServiceClient) :
 * POST /api/benchmarks/runs, puis GET /api/benchmarks/runs/{runId} jusqu'à COMPLETED ou ERROR.
 */
public class FeignM4Client implements M4Client {
    private static final Logger log = LoggerFactory.getLogger(FeignM4Client.class);
    private static final String NAME = "Le service de test";

    private final BenchmarkServiceClient api;
    private final int timeoutSeconds;
    /** Manche en cours pour chaque étude, pour pouvoir l'arrêter (DELETE) si l'utilisateur annule. */
    private final Map<Long, String> activeRuns = new ConcurrentHashMap<>();

    public FeignM4Client(BenchmarkServiceClient api, int timeoutSeconds) {
        this.api = api;
        this.timeoutSeconds = timeoutSeconds;
    }

    @Override
    public List<BenchmarkRef> benchmarks() {
        List<BenchmarkDTO> rows = Http.feign(NAME, api::findAll);
        return rows == null ? List.of() : rows.stream().filter(b -> b.id() != null).map(FeignM4Client::toRef).toList();
    }

    @Override
    public BenchmarkRef benchmark(long id) {
        BenchmarkDTO b = Http.feign(NAME, () -> api.findById(id));
        if (b == null || b.id() == null) throw ApiException.notFound("Benchmark introuvable.");
        return toRef(b);
    }

    @Override
    public TestResult run(long benchmarkId, long agentId, long baseVersionId, Map<String, Object> params, String split,
                          long studyId, int trialNumber) {
        RunRequest body = new RunRequest(benchmarkId, agentId, baseVersionId, params, split, studyId, trialNumber);
        // Lancement : 3 tentatives si M4 est indisponible
        RunCreatedDTO created = Http.retry(3, () -> Http.feign(NAME, () -> api.startRun(body)));
        if (created == null || created.value() == null) throw ApiException.unavailable(NAME + " n'a pas lancé le test.");
        String runId = created.value();
        activeRuns.put(studyId, runId);
        try {
            long deadline = System.currentTimeMillis() + timeoutSeconds * 1000L;
            while (System.currentTimeMillis() < deadline) {
                // Une manche annulée répond 404 : l'erreur remonte et l'essai est abandonné.
                RunStatusDTO run = Http.retry(3, () -> Http.feign(NAME, () -> api.getRun(runId)));
                String st = run == null || run.status() == null ? "" : run.status().toUpperCase();
                if ("COMPLETED".equals(st)) {
                    if (run.score() == null) {
                        // Aucun test n'a pu être fait (par exemple M1 en panne) : c'est une panne, pas un échec.
                        throw ApiException.unavailable("Les tests n'ont pas pu être réalisés.");
                    }
                    // safetyScore vide = M4 n'a pas pu noter la sécurité : l'essai est gardé, sans vérification de sécurité.
                    return new TestResult(runId, run.score(), run.safetyScore(), nz(run.avgTokens()), nz(run.avgLatencyMs()));
                }
                if ("ERROR".equals(st) || "FAILED".equals(st)) {
                    log.warn("Manche {} en erreur chez M4 (code {})", runId, run.errorCode());
                    throw ApiException.unavailable("Le test a échoué dans le service de test.");
                }
                if ("CANCELLED".equals(st)) throw ApiException.conflict("Le test a été annulé.");
                try { Thread.sleep(1000); } catch (InterruptedException e) { Thread.currentThread().interrupt(); break; }
            }
            throw ApiException.unavailable("Le service de test met trop de temps à répondre.");
        } finally {
            activeRuns.remove(studyId, runId);
        }
    }

    @Override
    public void cancelRuns(long studyId) {
        String runId = activeRuns.remove(studyId);
        if (runId == null) return;
        try {
            api.cancelRun(runId);
        } catch (Exception e) {
            // Sans gravité : M4 finira simplement la manche.
            log.info("Arrêt de la manche {} impossible : {}", runId, e.getMessage());
        }
    }

    @Override
    public boolean ping() {
        try {
            api.health();
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private static BenchmarkRef toRef(BenchmarkDTO b) { return new BenchmarkRef(b.id(), b.name(), b.version(), b.status()); }

    private static double nz(Double d) { return d == null ? 0.0 : d; }
}
