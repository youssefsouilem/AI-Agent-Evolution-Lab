package tn.esprit.mission.client;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration;
import org.springframework.boot.autoconfigure.orm.jpa.HibernateJpaAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import tn.esprit.mission.dto.M6CheckRequest;
import tn.esprit.mission.service.M6AccessTokenProvider;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(classes = DiscoveryClientsTest.Config.class, webEnvironment = SpringBootTest.WebEnvironment.NONE,
    properties = {"spring.cloud.config.enabled=false", "eureka.client.enabled=false", "m1.base-url=", "m6.base-url=",
        "spring.cloud.loadbalancer.cache.enabled=false", "security.enabled=false"})
class DiscoveryClientsTest {
    static final List<String> received = new CopyOnWriteArrayList<>();
    static final HttpServer upstream = server();
    @Configuration
    @EnableAutoConfiguration(exclude = {DataSourceAutoConfiguration.class, HibernateJpaAutoConfiguration.class})
    @EnableFeignClients(clients = {AgentClient.class, M1ProvisioningApi.class, M6Client.class})
    @Import(M6AccessTokenProvider.class)
    static class Config {}

    static HttpServer server() {
        try {
            var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            server.createContext("/", exchange -> {
                received.add(exchange.getRequestMethod() + " " + exchange.getRequestURI() + " " + exchange.getRequestHeaders().getFirst("Authorization"));
                String body = exchange.getRequestURI().getPath().equals("/api/agents") ? "[]" : "{\"id\":1}";
                byte[] bytes = body.getBytes(java.nio.charset.StandardCharsets.UTF_8);
                exchange.getResponseHeaders().set("Content-Type", "application/json");
                exchange.sendResponseHeaders(200, bytes.length);
                try (var output = exchange.getResponseBody()) { output.write(bytes); }
            });
            server.start(); return server;
        } catch (Exception e) { throw new IllegalStateException(e); }
    }
    @DynamicPropertySource
    static void discovery(DynamicPropertyRegistry registry) {
        String uri = "http://127.0.0.1:" + upstream.getAddress().getPort();
        registry.add("spring.cloud.discovery.client.simple.instances.agent-service[0].uri", () -> uri);
        registry.add("spring.cloud.discovery.client.simple.instances.AnomalyDetection[0].uri", () -> uri);
    }
    @Autowired AgentClient catalogue;
    @Autowired M1ProvisioningApi provisioning;
    @Autowired M6Client monitoring;
    @AfterEach void clear() { SecurityContextHolder.clearContext(); }
    @org.junit.jupiter.api.AfterAll static void stopServer() { upstream.stop(0); }

    @Test
    void resolvesAllClientsByServiceNameAndPreservesAuthentication() throws Exception {
        var jwt = Jwt.withTokenValue("caller-discovery").header("alg", "RS256").subject("alice")
            .expiresAt(Instant.now().plusSeconds(120)).build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt, List.of()));
        assertTrue(catalogue.findAll().isEmpty());
        provisioning.provision(new ObjectMapper().readTree("{}"), "Bearer caller-discovery", null, null);
        assertEquals(1L, monitoring.check(new M6CheckRequest(1L, 2L, 3L, 100, 20, 0, "SUCCESS", null)).id());
        assertTrue(received.contains("GET /api/agents Bearer caller-discovery"));
        assertTrue(received.contains("POST /api/agents/provision Bearer caller-discovery"));
        assertTrue(received.contains("POST /api/anomaly-checks Bearer caller-discovery"));
    }
}
