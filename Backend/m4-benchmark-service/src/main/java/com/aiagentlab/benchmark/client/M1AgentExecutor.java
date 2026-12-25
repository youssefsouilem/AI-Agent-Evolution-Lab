package com.aiagentlab.benchmark.client;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Vrai agent : M4 appelle M1 en HTTP. Remplace SimulatedAgentExecutor quand m4.m1.url est renseigné.
 *
 * Contrat attendu de M1 (à valider avec l'équipe M1, voir docs/M4-API.md) :
 *   POST {m4.m1.url}{m4.m1.execute-path}   (par défaut /api/agents/versions/{id}/execute)
 *   corps    : { "input": "la question" }
 *   réponse  : { "output": "...", "toolCalls": ["outil1"], "latencyMs": 600, "tokens": 80 }
 *   erreurs  : 503/502 = agent en panne, 504 = délai dépassé
 * Si M1 ne renvoie pas latencyMs, M4 mesure lui-même la durée de l'appel.
 */
public class M1AgentExecutor implements AgentExecutor {

    private final ObjectMapper mapper;
    private final String baseUrl;
    private final String executePath;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();

    public M1AgentExecutor(ObjectMapper mapper, String baseUrl, String executePath) {
        this.mapper = mapper;
        this.baseUrl = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
        this.executePath = executePath;
    }

    @Override
    public AgentResponse execute(AgentRequest request) throws AgentUnavailableException, AgentTimeoutException {
        boolean fromM5 = request.agentId() != null;
        String url = fromM5
                ? baseUrl + "/api/agents/" + request.agentId() + "/execute"
                : baseUrl + executePath.replace("{id}", String.valueOf(request.agentVersionId()));
        long start = System.currentTimeMillis();
        try {
            Map<String, Object> payload = new java.util.HashMap<>();
            payload.put("input", request.input());
            if (fromM5) {
                payload.put("versionId", request.agentVersionId());
                if (request.overrides() != null && !request.overrides().isEmpty()) {
                    payload.put("overrides", request.overrides());
                }
            }
            String body = mapper.writeValueAsString(payload);
            HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(url))
                    .timeout(Duration.ofMillis(Math.max(1000, request.timeoutMs())))
                    .header("Content-Type", "application/json");
            if (request.authorization() != null) {
                builder.header("Authorization", request.authorization());
            }
            HttpRequest http1 = builder.POST(HttpRequest.BodyPublishers.ofString(body)).build();
            HttpResponse<String> response = http.send(http1, HttpResponse.BodyHandlers.ofString());
            int status = response.statusCode();
            if (status == 504) {
                throw new AgentTimeoutException("M1 a répondu 504 (délai dépassé)");
            }
            if (status < 200 || status >= 300) {
                throw new AgentUnavailableException("M1 a répondu " + status);
            }
            return toResponse(mapper.readTree(response.body()), System.currentTimeMillis() - start);
        } catch (HttpTimeoutException e) {
            throw new AgentTimeoutException("M1 n'a pas répondu dans le délai");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AgentUnavailableException("Appel à M1 interrompu");
        } catch (IOException e) {
            throw new AgentUnavailableException("M1 injoignable : " + e.getMessage());
        }
    }

    private AgentResponse toResponse(JsonNode node, long measuredMs) {
        List<String> tools = new ArrayList<>();
        for (JsonNode t : node.path("toolCalls")) {
            tools.add(t.isTextual() ? t.asText() : t.path("name").asText());
        }
        long latency = node.hasNonNull("latencyMs") ? node.path("latencyMs").asLong() : measuredMs;
        return new AgentResponse(node.path("output").asText(""), latency, node.path("tokens").asInt(0), tools);
    }

    @Override
    public boolean simulated() {
        return false;
    }
}
