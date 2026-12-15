package com.example.anomalydetection.client;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.server.ResponseStatusException;

/**
 * HTTP client for the Python FastAPI anomaly engine (Isolation Forest).
 * Internal scoring/model lookup calls fall back to deterministic rules; proxy calls
 * preserve engine errors so API clients can see failed requests.
 */
@Component
public class AnomalyEngineClient {
    private static final Logger log = LoggerFactory.getLogger(AnomalyEngineClient.class);

    private final boolean enabled;
    private final RestClient rest;

    public AnomalyEngineClient(@Value("${anomaly.engine.enabled:true}") boolean enabled,
                               @Value("${anomaly.engine.base-url:http://localhost:8000}") String baseUrl,
                               @Value("${anomaly.engine.connect-timeout-ms:1000}") int connectTimeoutMs,
                               @Value("${anomaly.engine.read-timeout-ms:2000}") int readTimeoutMs) {
        this.enabled = enabled;
        HttpClient http = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(Duration.ofMillis(connectTimeoutMs))
                .build();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(http);
        factory.setReadTimeout(Duration.ofMillis(readTimeoutMs));
        this.rest = RestClient.builder().baseUrl(baseUrl).requestFactory(factory).build();
    }

    /** POST /score : Isolation Forest score for one execution. */
    public Optional<EngineScore> score(long durationMs, int tokensUsed, int retryCount) {
        if (!enabled) return Optional.empty();
        try {
            EngineScore result = rest.post().uri("/score")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(new ScoreRequest(durationMs, tokensUsed, retryCount))
                    .retrieve()
                    .body(EngineScore.class);
            return Optional.ofNullable(result);
        } catch (RestClientException e) {
            log.warn("Anomaly engine /score unavailable, using rules only: {}", e.getMessage());
            return Optional.empty();
        }
    }

    /** GET /model/info : metadata of the model currently loaded by the engine. */
    public Optional<EngineModelInfo> modelInfo() {
        if (!enabled) return Optional.empty();
        try {
            return Optional.ofNullable(rest.get().uri("/model/info").retrieve().body(EngineModelInfo.class));
        } catch (RestClientException e) {
            log.warn("Anomaly engine /model/info unavailable: {}", e.getMessage());
            return Optional.empty();
        }
    }

    /** GET /health : true when the engine answers. */
    public boolean isUp() {
        if (!enabled) return false;
        try {
            rest.get().uri("/health").retrieve().toBodilessEntity();
            return true;
        } catch (RestClientException e) {
            return false;
        }
    }

    public EngineHealth health() {
        return get("/health", EngineHealth.class);
    }

    public EngineModelInfo modelInfoForApi() {
        return get("/model/info", EngineModelInfo.class);
    }

    public EngineReloadResult reloadModel() {
        return post("/model/reload", null, EngineReloadResult.class);
    }

    public EngineScore scoreForApi(ScoreRequest request) {
        return post("/score", Map.of(
                "durationMs", request.durationMs(),
                "tokensUsed", request.tokensUsed(),
                "retryCount", request.retryCount()), EngineScore.class);
    }

    public EngineDetectResponse detect(EngineDetectRequest request) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("executionId", request.executionId());
        body.put("durationMs", request.durationMs());
        body.put("tokensUsed", request.tokensUsed());
        body.put("retryCount", request.retryCount());
        body.put("status", request.status());
        if (request.maxAttempts() != null) body.put("maxAttempts", request.maxAttempts());
        if (request.timeoutMs() != null) body.put("timeoutMs", request.timeoutMs());
        return post("/detect", body, EngineDetectResponse.class);
    }

    private <T> T get(String path, Class<T> responseType) {
        ensureEnabled();
        try {
            return rest.get().uri(path).retrieve().body(responseType);
        } catch (RestClientResponseException e) {
            throw engineResponseException(e);
        } catch (RestClientException e) {
            throw unavailableException(e);
        }
    }

    private <T> T post(String path, Object request, Class<T> responseType) {
        ensureEnabled();
        try {
            if (request == null) {
                return rest.post().uri(path).retrieve().body(responseType);
            }
            return rest.post().uri(path)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(request)
                    .retrieve()
                    .body(responseType);
        } catch (RestClientResponseException e) {
            throw engineResponseException(e);
        } catch (RestClientException e) {
            throw unavailableException(e);
        }
    }

    private void ensureEnabled() {
        if (!enabled) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Anomaly engine is disabled");
        }
    }

    private ResponseStatusException engineResponseException(RestClientResponseException e) {
        String details = e.getResponseBodyAsString();
        return new ResponseStatusException(e.getStatusCode(),
                "Anomaly engine returned " + e.getStatusCode()
                        + (details.isBlank() ? "" : ": " + details), e);
    }

    private ResponseStatusException unavailableException(RestClientException e) {
        return new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Anomaly engine is unavailable", e);
    }

    public record ScoreRequest(long durationMs, int tokensUsed, int retryCount) {}

    public record EngineScore(double anomalyScore, double thresholdScore, boolean outlier, String modelVersion) {}

    public record EngineModelInfo(String name, String algorithm, Double contamination, Double thresholdScore,
                                  List<String> features, Integer trainingRows, String dataSource,
                                  Boolean active, String trainedAt) {}

    public record EngineHealth(String status, boolean modelLoaded) {}

    public record EngineReloadResult(boolean reloaded, String model) {}

    public record EngineDetectRequest(long executionId, long durationMs, int tokensUsed, int retryCount,
                                      String status, Integer maxAttempts, Long timeoutMs) {}

    public record EngineDetectResponse(long executionId, boolean anomalyDetected, String severity, String reason,
                                       boolean blocking, String source, Double anomalyScore) {}
}
