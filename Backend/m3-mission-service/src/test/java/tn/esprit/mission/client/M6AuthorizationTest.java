package tn.esprit.mission.client;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import feign.Feign;
import feign.Retryer;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.cloud.openfeign.support.SpringMvcContract;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.client.RestClient;
import tn.esprit.mission.dto.M6CheckRequest;
import tn.esprit.mission.dto.M6CheckResponse;
import tn.esprit.mission.exception.MonitoringUnavailableException;
import tn.esprit.mission.service.M6AccessTokenProvider;
import static org.junit.jupiter.api.Assertions.*;

class M6AuthorizationTest {
    @AfterEach void clear() { SecurityContextHolder.clearContext(); }

    @Test void sendsUserJwtAndTechnicalTokenFromWorkerAndCachesTechnicalToken() throws Exception {
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        var tokenRequests = new AtomicInteger();
        var checks = new AtomicInteger();
        server.createContext("/token", exchange -> {
            tokenRequests.incrementAndGet();
            String form = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            boolean valid = form.contains("grant_type=client_credentials") && form.contains("client_id=m3-monitoring")
                && form.contains("client_secret=test-secret");
            byte[] body = "{\"access_token\":\"service-jwt\",\"expires_in\":300,\"token_type\":\"Bearer\"}".getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(valid ? 200 : 401, body.length);
            try(var out = exchange.getResponseBody()) { out.write(body); }
        });
        server.createContext("/api/anomaly-checks", exchange -> {
            String auth = exchange.getRequestHeaders().getFirst("Authorization");
            if (!List.of("Bearer user-jwt", "Bearer service-jwt").contains(auth)) {
                exchange.sendResponseHeaders(401, -1); exchange.close(); return;
            }
            checks.incrementAndGet();
            byte[] body = "{\"id\":1,\"executionId\":31,\"agentId\":5,\"agentVersionId\":51,\"anomalyDetected\":false,\"severity\":\"NONE\",\"reason\":\"NONE\",\"blocking\":false,\"source\":\"RULE\"}".getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, body.length);
            try(var out = exchange.getResponseBody()) { out.write(body); }
        });
        server.start();
        var worker = Executors.newSingleThreadExecutor();
        try {
            String base = "http://127.0.0.1:" + server.getAddress().getPort();
            var provider = new M6AccessTokenProvider(RestClient.builder(), base + "/token", "m3-monitoring", "test-secret", true);
            var mapper = new ObjectMapper();
            var api = Feign.builder().contract(new SpringMvcContract()).retryer(Retryer.NEVER_RETRY)
                .requestInterceptor(new M6ClientConfiguration().m6Authorization(provider))
                .encoder((body, type, template) -> {
                    try { template.body(mapper.writeValueAsString(body)); }
                    catch (Exception error) { throw new IllegalArgumentException(error); }
                })
                .decoder((response, type) -> mapper.readValue(response.body().asInputStream(), M6CheckResponse.class))
                .target(M6Client.class, base);
            var request = new M6CheckRequest(31L, 5L, 51L, 100L, 10, 0, "SUCCESS", null);
            var jwt = Jwt.withTokenValue("user-jwt").header("alg", "RS256").subject("alice")
                .expiresAt(Instant.now().plusSeconds(60)).build();
            SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt, List.of()));
            assertEquals(31L, api.check(request).executionId());
            assertEquals(0, tokenRequests.get());
            // Le worker n'hérite pas de la session : il obtient son propre jeton technique.
            assertEquals(31L, worker.submit(() -> api.check(request)).get().executionId());
            assertEquals(31L, worker.submit(() -> api.check(request)).get().executionId());
            assertEquals(1, tokenRequests.get());
            assertEquals(3, checks.get());
        } finally { worker.shutdownNow(); server.stop(0); }
    }

    @Test void securedWorkerFailsClosedWithoutCredentialsAndDevelopmentRemainsExplicit() {
        var secure = new M6AccessTokenProvider(RestClient.builder(), "http://localhost/token", "", "", true);
        assertThrows(MonitoringUnavailableException.class, secure::accessToken);
        assertNull(new M6AccessTokenProvider(RestClient.builder(), "http://localhost/token", "", "", false).accessToken());
    }

    @Test void expiredCallerCannotSwitchToTechnicalIdentity() {
        var jwt = Jwt.withTokenValue("expired-jwt").header("alg", "RS256").subject("alice")
            .issuedAt(Instant.now().minusSeconds(120)).expiresAt(Instant.now().minusSeconds(60)).build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt, List.of()));
        var provider = new M6AccessTokenProvider(RestClient.builder(), "http://localhost/token", "client", "secret", true);
        assertThrows(MonitoringUnavailableException.class, provider::accessToken);
    }

    @Test void failedTokenEndpointDoesNotLeakSecretOrSendAnonymousRequest() throws Exception {
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/token", exchange -> { exchange.sendResponseHeaders(401, -1); exchange.close(); });
        server.start();
        try {
            var provider = new M6AccessTokenProvider(RestClient.builder(), "http://127.0.0.1:" + server.getAddress().getPort() + "/token", "client", "private-secret", true);
            var error = assertThrows(MonitoringUnavailableException.class, provider::accessToken);
            assertFalse(error.getMessage().contains("private-secret"));
            assertNull(error.getCause());
        } finally { server.stop(0); }
    }

    @Test void renewsTechnicalTokenAfterExpiration() throws Exception {
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        var requests = new AtomicInteger();
        server.createContext("/token", exchange -> {
            int number = requests.incrementAndGet();
            byte[] body = ("{\"access_token\":\"token-" + number + "\",\"expires_in\":1,\"token_type\":\"Bearer\"}").getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, body.length);
            try(var out = exchange.getResponseBody()) { out.write(body); }
        });
        server.start();
        try {
            var provider = new M6AccessTokenProvider(RestClient.builder(), "http://127.0.0.1:" + server.getAddress().getPort() + "/token", "client", "secret", true);
            assertEquals("token-1", provider.accessToken());
            Thread.sleep(1100);
            assertEquals("token-2", provider.accessToken());
            assertEquals(2, requests.get());
        } finally { server.stop(0); }
    }
}
