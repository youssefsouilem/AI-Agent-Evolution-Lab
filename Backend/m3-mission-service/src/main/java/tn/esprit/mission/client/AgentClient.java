package tn.esprit.mission.client;

import java.util.List;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import tn.esprit.mission.dto.AgentDTO;
import tn.esprit.mission.dto.AgentVersionResponse;

@FeignClient(name = "m1-agent-service", contextId = "m1Catalog",
    url = "${m1.base-url:http://localhost:8081}", configuration = AgentClientConfiguration.class)
public interface AgentClient {
    @GetMapping("/api/agents")
    List<AgentDTO> findAll();

    @GetMapping("/api/agents/{id}")
    AgentDTO findById(@PathVariable("id") Long id);

    @GetMapping("/api/agents/{id}/versions")
    List<AgentVersionResponse> findVersionsByAgentId(@PathVariable("id") Long id);
}
