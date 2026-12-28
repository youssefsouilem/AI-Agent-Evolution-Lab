package com.esprit.microservice.mcpsecurity.client;

import java.util.List;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * Client OpenFeign vers M1 (Agent Management). Le nom est celui du service dans Eureka :
 * Feign + Eureka choisissent l'instance, comme la Gateway avec lb://.
 */
@FeignClient(name = "${m2.agents.service-name:agent-service}")
public interface AgentClient {

    /** 404 si l'agent n'existe pas ou n'appartient pas à l'utilisateur du jeton. */
    @GetMapping("/api/agents/{id}")
    AgentDto getAgent(@PathVariable("id") Long id);

    /** Agents de l'utilisateur ; tous les agents si le jeton est celui d'un administrateur (all=true). */
    @GetMapping("/api/agents")
    List<AgentDto> listAgents(@RequestParam("all") boolean all);

    @GetMapping("/api/agents/{id}/versions")
    List<VersionDto> listVersions(@PathVariable("id") Long id);

    /** Seuls les champs utiles à M2 ; les autres champs de M1 sont ignorés. */
    record AgentDto(Long id, String name) {
    }

    record VersionDto(Long id, Long agentId) {
    }
}
