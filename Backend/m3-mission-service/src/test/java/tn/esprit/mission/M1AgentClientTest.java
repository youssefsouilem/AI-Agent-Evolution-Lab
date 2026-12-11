package tn.esprit.mission;

import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import feign.Feign;
import feign.Retryer;
import org.springframework.cloud.openfeign.support.SpringMvcContract;
import org.springframework.cloud.openfeign.support.SpringDecoder;
import org.springframework.boot.autoconfigure.http.HttpMessageConverters;
import tn.esprit.mission.client.AgentClient;
import tn.esprit.mission.exception.AgentCatalogUnavailableException;
import tn.esprit.mission.service.AgentCatalogService;

import static org.junit.jupiter.api.Assertions.*;

class M1AgentClientTest {
    @Test
    void retrievesAgentByIdAndPreservesMissingAgentError() throws Exception {
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/agents/", exchange -> {
            String path = exchange.getRequestURI().getPath();
            if (path.equals("/api/agents/99")) {
                exchange.sendResponseHeaders(404, -1);
                exchange.close();
                return;
            }
            String body = path.endsWith("/versions")
                ? "[{\"id\":421,\"versionNumber\":2,\"active\":true}]"
                : "{\"id\":42,\"name\":\"Agent M1\",\"status\":\"ACTIVE\"}";
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, bytes.length);
            try (var output = exchange.getResponseBody()) { output.write(bytes); }
        });
        server.start();
        try {
            var service = client(server);
            assertEquals(42L, service.getAgentById(42L).getId());
            assertEquals(421L, service.getAgentById(42L).getVersions().get(0).id());
            assertThrows(tn.esprit.mission.exception.ResourceNotFoundException.class,
                () -> service.getAgentById(99L));
        } finally { server.stop(0); }
    }

    @Test
    void retrievesCatalogueAndSeparateVersions() throws Exception {
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/agents", exchange -> {
            String body = exchange.getRequestURI().getPath().endsWith("/versions")
                ? "[{\"id\":421,\"versionNumber\":2,\"active\":true,\"model\":\"test\"}]"
                : "[{\"id\":42,\"name\":\"Agent M1\",\"status\":\"ACTIVE\"}]";
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, bytes.length);
            try (var output = exchange.getResponseBody()) { output.write(bytes); }
        });
        server.start();
        try {
            var client = client(server);
            var agents = client.getAgents();
            assertEquals(42L, agents.get(0).getId());
            assertEquals(421L, agents.get(0).getVersions().get(0).id());
        } finally { server.stop(0); }
    }

    @Test
    void upstreamFailureDoesNotReturnMockAgents() throws Exception {
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/agents", exchange -> {
            exchange.sendResponseHeaders(503, -1);
            exchange.close();
        });
        server.start();
        try {
            assertThrows(AgentCatalogUnavailableException.class, () -> client(server).getAgents());
        } finally { server.stop(0); }
    }

    @Test
    void forwardsServiceTokenToCatalogueAndVersions() throws Exception {
        var requests = new java.util.concurrent.atomic.AtomicInteger();
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/agents", exchange -> {
            if (!"Bearer test-service-token".equals(exchange.getRequestHeaders().getFirst("Authorization"))) {
                exchange.sendResponseHeaders(401, -1);
                exchange.close();
                return;
            }
            requests.incrementAndGet();
            String body = exchange.getRequestURI().getPath().endsWith("/versions")
                ? "[{\"id\":421,\"versionNumber\":2,\"active\":true,\"model\":\"test\"}]"
                : "[{\"id\":42,\"name\":\"Agent M1\",\"status\":\"ACTIVE\"}]";
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, bytes.length);
            try (var output = exchange.getResponseBody()) { output.write(bytes); }
        });
        server.start();
        try {
            var client = service(api(server, "test-service-token"));
            assertEquals(421L, client.getAgents().get(0).getVersions().get(0).id());
            assertEquals(2, requests.get());
        } finally { server.stop(0); }
    }

    private AgentClient api(HttpServer server, String token) {
        return Feign.builder().contract(new SpringMvcContract())
            .decoder(new SpringDecoder(() -> new HttpMessageConverters()))
            .requestInterceptor(new tn.esprit.mission.client.AgentClientConfiguration().authorization(token))
            .retryer(Retryer.NEVER_RETRY)
            .target(AgentClient.class, "http://127.0.0.1:" + server.getAddress().getPort());
    }

    private AgentCatalogService client(HttpServer server) {
        return service(api(server, ""));
    }

    private AgentCatalogService service(AgentClient api) {
        var service = new AgentCatalogService();
        org.springframework.test.util.ReflectionTestUtils.setField(service, "agentServiceClient", api);
        org.springframework.test.util.ReflectionTestUtils.setField(service, "m1Enabled", true);
        return service;
    }
}
