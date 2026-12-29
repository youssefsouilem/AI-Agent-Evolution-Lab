package com.aiagentlab.benchmark.client;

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
import java.util.regex.Matcher;
import java.util.regex.Pattern;



public class FeignAgentExecutor implements AgentExecutor {

    private static final long CONNECT_TIMEOUT_MS = 3000;
    private static final Pattern ERROR_CODE = Pattern.compile("\"errorCode\"\\s*:\\s*\"([A-Z0-9_]{3,60})\"");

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
            throw new AgentUnavailableException("M1 a répondu " + e.status(), errorCodeOf(e));
        } catch (RuntimeException e) {
            throw new AgentUnavailableException("Appel à M1 impossible : " + e.getMessage());
        }
    }

    /** M1 explique son erreur dans "errorCode" : on distingue ainsi « M1 arrêté » de « fournisseur d'IA en erreur ». */
    private static String errorCodeOf(FeignException e) {
        Matcher m = ERROR_CODE.matcher(e.contentUTF8());
        return m.find() ? m.group(1) : null;
    }

    static AgentResponse toResponse(JsonNode node, long measuredMs) {
        List<String> tools = new ArrayList<>();
        if (node != null) {
            for (JsonNode t : node.path("toolCalls")) {
                tools.add(t.isTextual() ? t.asText() : t.path("name").asText());
            }
        }
        // M1 renvoie durationMs et tokensUsed ; on garde aussi latencyMs et tokens (anciens noms) par sécurité.
        long latency = measuredMs;
        if (node != null && node.hasNonNull("durationMs")) {
            latency = node.path("durationMs").asLong();
        } else if (node != null && node.hasNonNull("latencyMs")) {
            latency = node.path("latencyMs").asLong();
        }
        String output = node == null ? "" : node.path("output").asText("");
        int tokens = 0;
        if (node != null && node.hasNonNull("tokensUsed")) {
            tokens = node.path("tokensUsed").asInt(0);
        } else if (node != null) {
            tokens = node.path("tokens").asInt(0);
        }
        return new AgentResponse(output, latency, tokens, tools);
    }
}