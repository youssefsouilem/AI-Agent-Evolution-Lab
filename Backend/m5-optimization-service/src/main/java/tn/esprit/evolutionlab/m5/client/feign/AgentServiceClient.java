package tn.esprit.evolutionlab.m5.client.feign;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.*;
import tn.esprit.evolutionlab.m5.client.dto.AgentDTO;
import tn.esprit.evolutionlab.m5.client.dto.CreateVersionRequest;
import tn.esprit.evolutionlab.m5.client.dto.CreatedVersionDTO;
import tn.esprit.evolutionlab.m5.client.dto.VersionDTO;

import java.util.List;
import java.util.Map;

/**
 * Client Feign vers M1 (service des agents).
 * name : nom du service dans Eureka. url : vide = M5 trouve M1 grâce à Eureka ; sinon adresse directe.
 */
@FeignClient(name = "${m5.m1-service:agent-service}", url = "${m5.m1-url:}", contextId = "agentServiceClient")
public interface AgentServiceClient {

    // Scénario 1 : lister les agents et leurs versions (formulaire "Nouvelle optimisation")
    @GetMapping("/api/agents")
    List<AgentDTO> findAgents();

    @GetMapping("/api/agents/{id}/versions")
    List<VersionDTO> findVersions(@PathVariable("id") Long agentId);

    // Scénario 2 : lire les réglages optimisables d'une version (catalogue)
    @GetMapping("/api/agents/{agentId}/versions/{versionId}/tunable-parameters")
    List<Map<String, Object>> findTunableParameters(@PathVariable("agentId") Long agentId, @PathVariable("versionId") Long versionId);

    // Scénario 4 : appliquer le résultat = créer une version, puis l'activer si l'utilisateur le demande
    @PostMapping("/api/agents/{id}/versions")
    CreatedVersionDTO createVersion(@PathVariable("id") Long agentId, @RequestBody CreateVersionRequest body);

    @PutMapping("/api/agents/{agentId}/versions/{versionId}/activate")
    void activateVersion(@PathVariable("agentId") Long agentId, @PathVariable("versionId") Long versionId);

    @GetMapping("/actuator/health")
    Map<String, Object> health();
}
