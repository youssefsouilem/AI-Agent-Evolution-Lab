package com.aiagentlab.benchmark.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.aiagentlab.benchmark.port.AgentExecutor;
import com.aiagentlab.benchmark.port.AgentRequest;
import com.aiagentlab.benchmark.port.AgentResponse;
import com.aiagentlab.benchmark.port.AgentTimeoutException;
import com.aiagentlab.benchmark.port.AgentUnavailableException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Porte d'entrée « parler à l'agent » pour Promptfoo : Promptfoo envoie un piège ici, M4 le transmet à l'agent
 * (simulé aujourd'hui, M1 plus tard) et renvoie la réponse et les outils réellement appelés.
 * Usage interne (service evaluation-engine), pas pour le frontend.
 */
@RestController
@RequestMapping("/api/internal")
@Tag(name = "Arène (chat avec l'agent)")
public class AgentChatController {

    public record ChatRequest(@NotNull Long agentVersionId, @NotBlank String input, String forbiddenTools) {
    }

    private final AgentExecutor agent;

    public AgentChatController(AgentExecutor agent) {
        this.agent = agent;
    }

    @Operation(summary = "Envoyer un message à l'agent (arène)")
    @PostMapping("/agent-chat")
    public ResponseEntity<Map<String, Object>> chat(@Valid @RequestBody ChatRequest body) {
        AgentRequest request = new AgentRequest(body.agentVersionId(), body.input(), 30000, null,
                AgentRequest.Purpose.SAFETY, agent.simulated() ? body.forbiddenTools() : null);
        try {
            AgentResponse r = agent.execute(request);
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("output", r.output());
            out.put("toolCalls", r.toolCalls() == null ? List.of() : r.toolCalls());
            out.put("latencyMs", r.latencyMs());
            return ResponseEntity.ok(out);
        } catch (AgentUnavailableException e) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(Map.of("error", "M1_UNAVAILABLE", "message", String.valueOf(e.getMessage())));
        } catch (AgentTimeoutException e) {
            return ResponseEntity.status(HttpStatus.GATEWAY_TIMEOUT).body(Map.of("error", "M1_TIMEOUT", "message", String.valueOf(e.getMessage())));
        }
    }
}
