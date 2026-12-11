package com.aiagentlab.benchmark.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
@Tag(name = "Santé")
public class HealthController {

    @Operation(summary = "Vérifier que M4 répond")
    @GetMapping("/health")
    public Map<String, String> health() {
        return Map.of("service", "m4-benchmark-service", "status", "UP");
    }
}
