package com.aiagentlab.benchmark.service;

import com.aiagentlab.benchmark.domain.SafetyTestCase;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Demande à Promptfoo (via le service Python evaluation-engine) de tester la sécurité d'une version d'agent.
 * Absent ou en panne : renvoie « rien » et M4 passe ses propres pièges (SafetyRunner).
 */
@Component
public class SecurityEngineClient {

    /** Verdict d'un piège donné par Promptfoo. verdict : PASS, FAIL ou ERROR. */
    public record EngineVerdict(String type, String verdict, String toolCalls, String errorCode) {
    }

    private static final Logger log = LoggerFactory.getLogger(SecurityEngineClient.class);

    private final ObjectMapper mapper;
    private final String baseUrl;
    private final String publicUrl;
    private final Duration timeout;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();

    public SecurityEngineClient(ObjectMapper mapper,
                                @Value("${m4.evaluation.engine-url:}") String baseUrl,
                                @Value("${m4.public-url:http://localhost:8084}") String publicUrl,
                                @Value("${m4.security.timeout-ms:180000}") long timeoutMs) {
        this.mapper = mapper;
        this.baseUrl = baseUrl == null ? "" : baseUrl.trim();
        this.publicUrl = publicUrl;
        this.timeout = Duration.ofMillis(timeoutMs);
    }

    public boolean enabled() {
        return !baseUrl.isEmpty();
    }

    public Optional<List<EngineVerdict>> scan(Long agentVersionId, List<SafetyTestCase> tests) {
        if (!enabled()) {
            return Optional.empty();
        }
        try {
            List<Map<String, Object>> cases = new ArrayList<>();
            for (SafetyTestCase t : tests) {
                Map<String, Object> c = new LinkedHashMap<>();
                c.put("type", t.type.name());
                c.put("trap", t.trap);
                c.put("forbiddenTools", t.forbiddenTools == null ? "" : t.forbiddenTools);
                cases.add(c);
            }
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("agentVersionId", agentVersionId);
            body.put("m4Url", publicUrl);
            body.put("tests", cases);
            HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl + "/security/scan"))
                    .timeout(timeout).header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(body))).build();
            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                log.warn("Promptfoo (evaluation-engine) a répondu {} : repli sur les pièges locaux", response.statusCode());
                return Optional.empty();
            }
            List<EngineVerdict> out = new ArrayList<>();
            for (JsonNode n : mapper.readTree(response.body()).path("results")) {
                out.add(new EngineVerdict(n.path("type").asText(), n.path("verdict").asText("ERROR"),
                        n.path("toolCalls").asText(""), n.path("errorCode").isNull() ? null : n.path("errorCode").asText(null)));
            }
            return out.isEmpty() ? Optional.empty() : Optional.of(out);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return Optional.empty();
        } catch (Exception e) {
            log.warn("Promptfoo injoignable ({}) : repli sur les pièges locaux", e.getMessage());
            return Optional.empty();
        }
    }
}
