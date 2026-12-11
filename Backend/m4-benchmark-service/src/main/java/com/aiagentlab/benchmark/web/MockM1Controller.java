package com.aiagentlab.benchmark.web;

import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * FAUX M1 pour tester OpenFeign sans lancer le vrai M1.
 * Actif seulement si la variable d'environnement MOCK_M1_ENABLED=true.
 * Dans ce cas, mettre aussi M1_URL=http://localhost:8084 : M4 s'appelle lui-même via Feign.
 */
@RestController
@RequestMapping("/api/agents")
@Tag(name = "Faux M1 (test)")
@ConditionalOnExpression("'${MOCK_M1_ENABLED:false}' == 'true'")
public class MockM1Controller {

    private static final List<Map<String, Object>> AGENTS = List.of(
            Map.of("id", 1, "name", "Agent Support", "description", "Répond aux clients", "status", "ACTIVE"),
            Map.of("id", 2, "name", "Agent Code", "description", "Aide à programmer", "status", "ACTIVE"),
            Map.of("id", 3, "name", "Agent Test", "description", "Agent de démonstration", "status", "INACTIVE"));

    @GetMapping
    public List<Map<String, Object>> list() {
        System.out.println("FAUX M1 a reçu : GET /api/agents");
        return AGENTS;
    }

    @GetMapping("/{id}")
    public ResponseEntity<Map<String, Object>> one(@PathVariable int id) {
        System.out.println("FAUX M1 a reçu : GET /api/agents/" + id);
        return AGENTS.stream().filter(a -> ((Integer) a.get("id")) == id).findFirst()
                .map(ResponseEntity::ok).orElse(ResponseEntity.notFound().build());
    }

    @PostMapping("/versions/{id}/execute")
    public Map<String, Object> execute(@PathVariable long id, @RequestBody Map<String, Object> body) {
        System.out.println("FAUX M1 a reçu : POST execute version " + id + " " + body);
        return Map.of("output", "Réponse du faux M1 à : " + body.get("input"),
                "latencyMs", 120, "tokens", 42, "toolCalls", List.of());
    }
}
