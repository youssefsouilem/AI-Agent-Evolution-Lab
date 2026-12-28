package com.aiagentlab.benchmark.web;

import com.aiagentlab.benchmark.dto.AgentDTO;
import com.aiagentlab.benchmark.dto.AgentVersionDTO;
import com.aiagentlab.benchmark.service.M1AgentService;
import feign.FeignException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Comme CandidateController de l'atelier : ces endpoints appellent M1 avec Feign (M1 doit tourner). */
@RestController
@RequestMapping("/api/benchmarks")
@Tag(name = "Appels à M1 (Feign)")
public class M1AgentController {

    @Autowired
    private M1AgentService m1AgentService;

    @GetMapping("/agents")
    @Operation(summary = "Liste des agents de M1 (appel Feign)")
    public List<AgentDTO> getAllAgents() {
        return m1AgentService.getAgents();
    }

    @GetMapping("/agents/{id}")
    @Operation(summary = "Un agent de M1 par id (appel Feign)")
    public AgentDTO getAgentById(@PathVariable("id") Long id) {
        return m1AgentService.getAgentById(id);
    }

    @GetMapping("/agents/{id}/versions")
    @Operation(summary = "Versions d'un agent de M1 (appel Feign)")
    public List<AgentVersionDTO> getAgentVersions(@PathVariable("id") Long id) {
        return m1AgentService.getVersions(id);
    }

    @GetMapping("/{id}/favorite-agents")
    @Operation(summary = "Agents favoris d'un benchmark")
    public List<AgentDTO> getFavoriteAgents(@PathVariable("id") Long id) {
        return m1AgentService.getFavoriteAgents(id);
    }

    @PostMapping("/{id}/favorite-agents/{agentId}")
    @Operation(summary = "Ajouter un agent de M1 aux favoris d'un benchmark")
    public ResponseEntity<String> saveFavoriteAgent(@PathVariable("id") Long id,
                                                    @PathVariable("agentId") Long agentId) {
        try {
            m1AgentService.getAgentById(agentId);
        } catch (FeignException.NotFound ex) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body("Agent not found with ID: " + agentId);
        }
        m1AgentService.saveFavoriteAgent(id, agentId);
        return ResponseEntity.ok("Agent saved as favorite successfully.");
    }
}
