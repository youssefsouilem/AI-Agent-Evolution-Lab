package tn.esprit.mission;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import feign.Feign;
import feign.Retryer;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.http.HttpMessageConverters;
import org.springframework.cloud.openfeign.support.*;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.mission.client.M1ProvisioningApi;
import tn.esprit.mission.service.M1ProvisioningClient;
import static org.junit.jupiter.api.Assertions.*;

class M1ProvisioningFeignTest {
    private final ObjectMapper mapper = new ObjectMapper();
    @AfterEach void clearAuthentication() { SecurityContextHolder.clearContext(); }

    @Test void forwardsJsonAndDevelopmentUserWithoutAdminPrivileges() throws Exception {
        roundTrip(false, 200);
    }

    @Test void forwardsJwtWithoutDevelopmentHeaders() throws Exception {
        roundTrip(true, 200);
    }

    @Test void preservesQuotaErrorWithoutRetryingPost() throws Exception {
        roundTrip(false, 403);
    }

    @Test void rejectsUnauthenticatedProductionBeforeCallingM1() {
        var client = new M1ProvisioningClient(null, mapper, false, true, "dev-user");
        var error = assertThrows(ResponseStatusException.class,
            () -> client.provision(mapper.createObjectNode()));
        assertEquals(401, error.getStatusCode().value());
    }

    private void roundTrip(boolean jwt, int status) throws Exception {
        var calls = new AtomicInteger();
        var received = new java.util.concurrent.atomic.AtomicReference<String>();
        var authorization = new java.util.concurrent.atomic.AtomicReference<String>();
        var devRole = new java.util.concurrent.atomic.AtomicReference<String>();
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/agents/provision", exchange -> {
            calls.incrementAndGet();
            received.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            authorization.set(exchange.getRequestHeaders().getFirst("Authorization"));
            devRole.set(exchange.getRequestHeaders().getFirst("X-Dev-Role"));
            byte[] response = (status == 200 ? "{\"agents\":[]}" : "{\"errorCode\":\"AGENT_QUOTA_EXCEEDED\"}").getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(status, response.length);
            try (var output = exchange.getResponseBody()) { output.write(response); }
        });
        server.start();
        try {
            var api = Feign.builder().contract(new SpringMvcContract())
                .encoder(new SpringEncoder(() -> new HttpMessageConverters()))
                .decoder(new SpringDecoder(() -> new HttpMessageConverters()))
                .retryer(Retryer.NEVER_RETRY)
                .target(M1ProvisioningApi.class, "http://127.0.0.1:" + server.getAddress().getPort());
            if (jwt) SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(
                Jwt.withTokenValue("test-jwt").header("alg", "none").subject("test-user").build()));
            var client = new M1ProvisioningClient(api, mapper, !jwt, jwt, "dev-user");
            var request = mapper.createObjectNode().put("proposalId", "same-request");
            if (status == 200) assertTrue(client.provision(request).has("agents"));
            else {
                var error = assertThrows(ResponseStatusException.class, () -> client.provision(request));
                assertEquals(403, error.getStatusCode().value());
                assertTrue(error.getReason().contains("Quota M1"));
            }
            assertEquals(request, mapper.readTree(received.get()));
            assertEquals(jwt ? "Bearer test-jwt" : null, authorization.get());
            assertEquals(jwt ? null : "USER", devRole.get());
            assertEquals(1, calls.get());
        } finally { server.stop(0); }
    }
}
