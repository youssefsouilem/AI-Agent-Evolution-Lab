package com.aiagentlab.benchmark.port;

import com.aiagentlab.benchmark.client.M1Client;
import com.fasterxml.jackson.databind.JsonNode;
import feign.FeignException;
import feign.Request;
import feign.RetryableException;
import java.net.SocketTimeoutException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * Vrai agent : M4 appelle M1 de façon synchrone avec OpenFeign (voir {@link com.aiagentlab.benchmark.client.M1Client}).
 * M4 attend la réponse de M1 avant de continuer.
 *
 * Erreurs : 504 ou délai dépassé = AgentTimeoutException ; M1 en panne, injoignable ou autre erreur HTTP =
 * AgentUnavailableException (jamais un faux succès). Les relances (1 s, 2 s, 4 s) sont faites par RetryPolicy,
 * donc Feign lui-même ne relance pas.
 */
public class FeignAgentExecutor implements AgentExecutor {

    private static final long CONNECT_TIMEOUT_MS = 3000;

    private final M1Client client;

    public FeignAgentExecutor(M1Client client) {
        this.client = client;
    }

    @Override
    public AgentResponse execute(AgentRequest request) throws AgentUnavailableException, AgentTimeoutException {
        long start = System.currentTimeMillis();
        Request.Options options = new Request.Options(CONNECT_TIMEOUT_MS, TimeUnit.MILLISECONDS,
                Math.max(1000, request.timeoutMs()), TimeUnit.MILLISECONDS, true);
        try {
            JsonNode node;
            if (request.agentId() != null) {
                // Manche lancée par M5 : vraie route de M1, avec la version, les réglages de l'essai et le jeton.
                Map<String, Object> body = new HashMap<>();
                body.put("versionId", request.agentVersionId());
                body.put("input", request.input());
                if (request.overrides() != null && !request.overrides().isEmpty()) {
                    body.put("overrides", request.overrides());
                }
                Map<String, String> headers = new HashMap<>();
                if (request.authorization() != null) {
                    headers.put("Authorization", request.authorization());
                }
                node = client.executeAgent(request.agentId(), body, headers, options);
            } else {
                node = client.execute(request.agentVersionId(), Map.of("input", request.input()), options);
            }
            return toResponse(node, System.currentTimeMillis() - start);
        } catch (RetryableException e) {
            if (e.getCause() instanceof SocketTimeoutException) {
                throw new AgentTimeoutException("M1 n'a pas répondu dans le délai");
            }
            throw new AgentUnavailableException("M1 injoignable : " + e.getMessage());
        } catch (FeignException e) {
            if (e.status() == 504) {
                throw new AgentTimeoutException("M1 a répondu 504 (délai dépassé)");
            }
            throw new AgentUnavailableException("M1 a répondu " + e.status());
        } catch (RuntimeException e) {
            throw new AgentUnavailableException("Appel à M1 impossible : " + e.getMessage());
        }
    }

    static AgentResponse toResponse(JsonNode node, long measuredMs) {
        List<String> tools = new ArrayList<>();
        if (node != null) {
            for (JsonNode t : node.path("toolCalls")) {
                tools.add(t.isTextual() ? t.asText() : t.path("name").asText());
            }
        }
        long latency = node != null && node.hasNonNull("latencyMs") ? node.path("latencyMs").asLong() : measuredMs;
        String output = node == null ? "" : node.path("output").asText("");
        int tokens = node == null ? 0 : node.path("tokens").asInt(0);
        return new AgentResponse(output, latency, tokens, tools);
    }

    @Override
    public boolean simulated() {
        return false;
    }
}
