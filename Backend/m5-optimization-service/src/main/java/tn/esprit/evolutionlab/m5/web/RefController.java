package tn.esprit.evolutionlab.m5.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.MediaType;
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
@RequestMapping(value = "/api/optimizations/refs", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Listes M1 / M4", description = "Agents, versions et benchmarks relayés depuis M1 et M4 avec Feign")
@ApiResponse(responseCode = "401", ref = "Unauthorized")
@ApiResponse(responseCode = "403", ref = "Forbidden")
@ApiResponse(responseCode = "503", ref = "ServiceUnavailable")
public class RefController {
    private final M1Client m1;
    private final M4Client m4;

    public RefController(M1Client m1, M4Client m4) {
        this.m1 = m1;
        this.m4 = m4;
    }

    @Operation(summary = "Agents de l'utilisateur (lus dans M1)")
    @ApiResponse(responseCode = "200", description = "Liste des agents")
    @GetMapping("/agents")
    public List<M1Client.AgentRef> agents() { return m1.agents(); }

    @Operation(summary = "Versions d'un agent (lues dans M1)")
    @ApiResponse(responseCode = "200", description = "Liste des versions")
    @ApiResponse(responseCode = "404", ref = "NotFound")
    @GetMapping("/agents/{agentId}/versions")
    public List<M1Client.VersionRef> versions(@Parameter(description = "Agent (dans M1)", example = "1") @PathVariable long agentId) {
        return m1.versions(agentId);
    }

    @Operation(summary = "Jeux de tests prêts (lus dans M4, sans les brouillons)")
    @ApiResponse(responseCode = "200", description = "Liste des jeux de tests")
    @GetMapping("/benchmarks")
    public List<M4Client.BenchmarkRef> benchmarks() {
        return m4.benchmarks().stream().filter(M4Client.BenchmarkRef::ready).toList();   // pas de brouillons
    }
}
