package tn.esprit.evolutionlab.m5.web;

import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tn.esprit.evolutionlab.m5.client.M1Client;
import tn.esprit.evolutionlab.m5.client.M4Client;

import java.util.List;

/**
 * Listes pour le formulaire "Nouvelle optimisation" (agents, versions, benchmarks), relayées depuis M1 et M4.
 * Le frontend n'a ainsi besoin de parler qu'à M5 pour ce formulaire.
 */
@RestController
@RequestMapping("/api/optimizations/refs")
@Tag(name = "Listes M1 / M4", description = "Agents, versions et benchmarks relayés depuis M1 et M4 avec Feign")
public class RefController {
    private final M1Client m1;
    private final M4Client m4;

    public RefController(M1Client m1, M4Client m4) {
        this.m1 = m1;
        this.m4 = m4;
    }

    @GetMapping("/agents")
    public List<M1Client.AgentRef> agents() { return m1.agents(); }

    @GetMapping("/agents/{agentId}/versions")
    public List<M1Client.VersionRef> versions(@PathVariable long agentId) { return m1.versions(agentId); }

    @GetMapping("/benchmarks")
    public List<M4Client.BenchmarkRef> benchmarks() {
        return m4.benchmarks().stream().filter(M4Client.BenchmarkRef::ready).toList();   // pas de brouillons
    }
}
