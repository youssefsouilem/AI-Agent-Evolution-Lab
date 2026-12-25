package com.aiagentlab.benchmark.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.aiagentlab.benchmark.client.AgentExecutor;
import com.aiagentlab.benchmark.client.SimulatedAgentExecutor;
import com.aiagentlab.benchmark.web.dto.SimulationRequest;
import jakarta.validation.Valid;
import java.util.Map;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Pour les démonstrations : simuler une panne ou un délai dépassé de l'agent. Absent en profil « prod ». */
@RestController
@RequestMapping("/api/dev/simulation")
@Profile("!prod")
@Tag(name = "Simulation de M1 (développement)")
public class DevSimulationController {

    private final AgentExecutor agent;

    public DevSimulationController(AgentExecutor agent) {
        this.agent = agent;
    }

    @Operation(summary = "Lire la simulation de M1")
    @GetMapping
    public Map<String, String> get() {
        return Map.of("mode", simulator().getMode().name());
    }

    @Operation(summary = "Changer la simulation de M1")
    @PutMapping
    public Map<String, String> set(@Valid @RequestBody SimulationRequest body) {
        try {
            simulator().setMode(SimulatedAgentExecutor.Mode.valueOf(body.mode().toUpperCase()));
        } catch (IllegalArgumentException e) {
            throw ApiException.badRequest("INVALID_MODE", "Mode attendu : OK, DOWN ou TIMEOUT");
        }
        return get();
    }

    private SimulatedAgentExecutor simulator() {
        if (agent instanceof SimulatedAgentExecutor s) {
            return s;
        }
        throw ApiException.conflict("NOT_SIMULATED", "L'agent réel est branché : pas de simulation");
    }
}
