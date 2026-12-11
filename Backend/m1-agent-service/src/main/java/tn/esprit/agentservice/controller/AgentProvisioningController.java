package tn.esprit.agentservice.controller;

import java.util.LinkedHashMap;
import java.util.Map;
import jakarta.validation.Valid;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import tn.esprit.agentservice.config.CurrentUser;
import tn.esprit.agentservice.dto.ProvisionAgentsRequest;
import tn.esprit.agentservice.service.AgentProvisioningService;

@RestController
@RequestMapping("/api/agents/provision")
public class AgentProvisioningController {
    private final AgentProvisioningService service;
    public AgentProvisioningController(AgentProvisioningService service) {this.service=service;}
    @PostMapping
    public Map<String,Map<String,String>> provision(@Valid @RequestBody ProvisionAgentsRequest request,Authentication authentication) {
        // Spring Boot 4 uses Jackson 3 for HTTP. Return plain values instead of a Jackson 2 tree.
        var result=new LinkedHashMap<String,Map<String,String>>();
        service.provision(request,CurrentUser.from(authentication)).fields().forEachRemaining(entry ->
            result.put(entry.getKey(),Map.of("agentId",entry.getValue().path("agentId").asText(),
                "agentVersionId",entry.getValue().path("agentVersionId").asText())));
        return result;
    }
}
