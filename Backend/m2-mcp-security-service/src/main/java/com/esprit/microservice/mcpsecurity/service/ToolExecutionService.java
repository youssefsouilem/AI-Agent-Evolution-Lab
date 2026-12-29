package com.esprit.microservice.mcpsecurity.service;

import static com.esprit.microservice.mcpsecurity.service.ServeurMcpService.payload;

import com.esprit.microservice.mcpsecurity.dto.Dtos.ExecuteRequest;
import com.esprit.microservice.mcpsecurity.dto.Dtos.ExecuteResponse;
import com.esprit.microservice.mcpsecurity.entity.OutilMCP;
import com.esprit.microservice.mcpsecurity.exception.ApiException;
import com.esprit.microservice.mcpsecurity.repository.OutilMcpRepository;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
public class ToolExecutionService {

    private final OutilMcpRepository outils;
    private final PermissionService permissions;
    private final McpClient mcpClient;
    private final EventPublisher events;
    private final AgentValidationService agentValidation;

    public ToolExecutionService(OutilMcpRepository outils, PermissionService permissions,
                                McpClient mcpClient, EventPublisher events,
                                AgentValidationService agentValidation) {
        this.agentValidation = agentValidation;
        this.outils = outils;
        this.permissions = permissions;
        this.mcpClient = mcpClient;
        this.events = events;
    }

    /**
     * Vérifie que l'agent appartient à l'utilisateur et qu'il a droit à l'outil, appelle le serveur MCP,
     * puis envoie le résultat à M7.
     */
    public ExecuteResponse execute(Long toolId, ExecuteRequest request) {
        OutilMCP outil = outils.findById(toolId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Outil introuvable : " + toolId));

        String agentId = agentValidation.resolveAgentId(request.agentId(), request.agentVersionId());
        agentValidation.ensureUsableByCaller(agentId);

        String reason = permissions.evaluate(outil, agentId);
        if (reason != null) {
            permissions.publishDenied(outil, agentId, reason);
            throw new ApiException(HttpStatus.FORBIDDEN, "Accès refusé à l'outil « " + outil.getNom() + " » : " + reason);
        }

        long start = System.currentTimeMillis();
        try {
            Map<String, Object> result = mcpClient.callTool(outil.getServeur(), outil.getNom(), request.arguments());
            // isError=true : l'outil a répondu, mais il refuse les arguments (protocole MCP)
            boolean erreurOutil = Boolean.TRUE.equals(result.get("isError"));
            long duration = System.currentTimeMillis() - start;
            publish(outil, agentId, erreurOutil ? "FAILED" : "SUCCESS", duration);
            return new ExecuteResponse(toolId, outil.getNom(), erreurOutil ? "INVALID" : "SUCCESS", duration,
                    McpClient.texte(result), result);
        } catch (ApiException e) {
            publish(outil, agentId, "FAILED", System.currentTimeMillis() - start);
            throw e;
        }
    }

    private void publish(OutilMCP outil, String agentId, String status, long duration) {
        events.publish("TOOL_EXECUTED", payload("toolId", outil.getId(), "toolName", outil.getNom(),
                "agentId", agentId, "status", status, "durationMs", duration));
    }
}
