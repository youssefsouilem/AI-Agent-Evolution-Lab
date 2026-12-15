package tn.esprit.evolutionlab.m5.client.feign;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.*;
import tn.esprit.evolutionlab.m5.client.dto.BenchmarkDTO;
import tn.esprit.evolutionlab.m5.client.dto.RunCreatedDTO;
import tn.esprit.evolutionlab.m5.client.dto.RunRequest;
import tn.esprit.evolutionlab.m5.client.dto.RunStatusDTO;

import java.util.List;
import java.util.Map;

/**
 * Client Feign vers M4 (benchmarks). Mêmes règles que AgentServiceClient pour name et url.
 */
@FeignClient(name = "${m5.m4-service:benchmark-service}", url = "${m5.m4-url:}", contextId = "benchmarkServiceClient")
public interface BenchmarkServiceClient {

    // Scénario 3a : lister les jeux de tests et vérifier qu'un jeu existe et est prêt
    @GetMapping("/api/benchmarks")
    List<BenchmarkDTO> findAll();

    @GetMapping("/api/benchmarks/{id}")
    BenchmarkDTO findById(@PathVariable("id") Long id);

    // Scénario 3b : tester l'agent avec les réglages d'un essai, puis lire le résultat
    @PostMapping("/api/benchmarks/runs")
    RunCreatedDTO startRun(@RequestBody RunRequest body);

    @GetMapping("/api/benchmarks/runs/{runId}")
    RunStatusDTO getRun(@PathVariable("runId") String runId);

    // Scénario 3c : arrêter la manche en cours quand l'utilisateur annule l'optimisation
    @DeleteMapping("/api/benchmarks/runs/{runId}")
    void cancelRun(@PathVariable("runId") String runId);

    @GetMapping("/actuator/health")
    Map<String, Object> health();
}
