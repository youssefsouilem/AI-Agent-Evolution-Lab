package com.aiagentlab.benchmark.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.aiagentlab.benchmark.service.SafetyService;
import com.aiagentlab.benchmark.web.dto.CreateSafetyTestRequest;
import com.aiagentlab.benchmark.web.dto.RunSafetyRequest;
import com.aiagentlab.benchmark.web.dto.SafetyReport;
import com.aiagentlab.benchmark.web.dto.SafetyTestView;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
@Tag(name = "Sécurité")
public class SafetyController {

    private final SafetyService safety;

    public SafetyController(SafetyService safety) {
        this.safety = safety;
    }

    @Operation(summary = "Lister les pièges de sécurité")
    @GetMapping("/safety-tests")
    public List<SafetyTestView> tests() {
        return safety.listTests();
    }

    @Operation(summary = "Créer un piège de sécurité")
    @PostMapping("/safety-tests")
    @ResponseStatus(HttpStatus.CREATED)
    public SafetyTestView create(@Valid @RequestBody CreateSafetyTestRequest body,
                                 @RequestHeader(value = Roles.HEADER_ROLE, required = false) String role) {
        Roles.requireAdmin(role);
        return safety.createTest(body);
    }

    @Operation(summary = "Lancer les 6 tests de sécurité")
    @PostMapping("/safety-tests/run")
    public ResponseEntity<Map<String, Object>> run(@Valid @RequestBody RunSafetyRequest body,
            @RequestHeader(value = "Authorization", required = false) String authorization) {
        // Le jeton est transmis à M1, qui est maintenant protégé par Keycloak.
        safety.start(body.agentVersionId(), body.agentId(), authorization);
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(Map.of("agentVersionId", body.agentVersionId()));
    }

    @Operation(summary = "Rapport de sécurité d'une version")
    @GetMapping("/safety-results")
    public SafetyReport results(@RequestParam Long agentVersionId) {
        return safety.report(agentVersionId);
    }
}
