package com.aiagentlab.benchmark.client;

import com.aiagentlab.benchmark.dto.AgentDTO;
import com.aiagentlab.benchmark.dto.AgentVersionDTO;
import com.fasterxml.jackson.databind.JsonNode;
import feign.Request;
import java.util.List;
import java.util.Map;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * Appel SYNCHRONE de M4 vers M1 avec OpenFeign (open source) : on écrit seulement l'interface,
 * Spring fabrique le client HTTP.
 *
 * <ul>
 *   <li>M1_URL rempli  : Feign appelle cette adresse directement (ex. http://localhost:8081).</li>
 *   <li>M1_URL vide + Eureka actif : Feign cherche le service « m1-service » dans Eureka (et répartit la charge).</li>
 * </ul>
 *
 * Adresse de l'endpoint : variable M1_EXECUTE_PATH (par défaut ci-dessous, à valider avec l'équipe M1).
 *
 * Contrat attendu de M1 :
 * <pre>
 * POST /api/agents/versions/{id}/execute
 * corps   : { "input": "la question" }
 * réponse : { "output": "...", "toolCalls": ["outil1"], "latencyMs": 600, "tokens": 80 }
 * </pre>
 */
@FeignClient(name = "${m4.m1.service-name:m1-service}", url = "${m4.m1.url:}")
public interface M1Client {

    /** Comme findAll() du TP : la liste des agents de M1. */
    @GetMapping("${m4.m1.agents-path:/api/agents}")
    List<AgentDTO> findAll();

    /** Comme findById(id) du TP : un agent de M1 par son identifiant. */
    @GetMapping("${m4.m1.agents-path:/api/agents}/{id}")
    AgentDTO findById(@PathVariable("id") Long id);

    /** Les versions d'un agent de M1 (route réelle : GET /api/agents/{agentId}/versions). */
    @GetMapping("${m4.m1.agents-path:/api/agents}/{agentId}/versions")
    List<AgentVersionDTO> findVersions(@PathVariable("agentId") Long agentId);

    /** Le délai (Request.Options) est choisi à chaque appel : 30 s pour la sécurité, autre valeur pour les défis. */
    @PostMapping("${m4.m1.execute-path:/api/agents/versions/{id}/execute}")
    JsonNode execute(@PathVariable("id") Long agentVersionId,
                     @RequestBody Map<String, Object> body,
                     Request.Options options);

    /**
     * Route réelle de M1 : POST /api/agents/{agentId}/execute
     * corps : { "versionId": 3, "input": "...", "overrides": { "temperature": 0.4 } }
     * headers : Authorization (jeton de l'utilisateur, M1 n'exécute que ses propres agents).
     */
    @PostMapping("${m4.m1.agents-path:/api/agents}/{agentId}/execute")
    JsonNode executeAgent(@PathVariable("agentId") Long agentId,
                          @RequestBody Map<String, Object> body,
                          @RequestHeader Map<String, String> headers,
                          Request.Options options);
}
