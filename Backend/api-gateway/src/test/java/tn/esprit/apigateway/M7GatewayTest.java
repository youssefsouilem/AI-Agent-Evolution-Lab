package tn.esprit.apigateway;

import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.ActiveProfiles;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {"eureka.client.enabled=false", "m7.local-access=true", "spring.cloud.loadbalancer.cache.enabled=false"})
@ActiveProfiles("m7-local")
class M7GatewayTest {
    private static final HttpServer UPSTREAM = upstream();
    @LocalServerPort int port;

    private static HttpServer upstream() {
        try {
            var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            server.createContext("/", exchange -> {
                String result = exchange.getRequestURI().toString() + "|" + exchange.getRequestHeaders().getFirst("X-Dev-User");
                byte[] bytes = result.getBytes(StandardCharsets.UTF_8);
                exchange.sendResponseHeaders(200, bytes.length);
                try (var output = exchange.getResponseBody()) { output.write(bytes); }
            });
            server.start();
            return server;
        } catch (Exception e) { throw new IllegalStateException(e); }
    }

    @DynamicPropertySource
    static void discovery(DynamicPropertyRegistry registry) {
        registry.add("spring.cloud.discovery.client.simple.instances.m7-analytics-service[0].uri",
                () -> "http://127.0.0.1:" + UPSTREAM.getAddress().getPort());
    }

    @AfterAll static void close() { UPSTREAM.stop(0); }

    @Test void forwardsM7PrefixAndLocalIdentity() throws Exception {
        var response = HttpClient.newHttpClient().send(HttpRequest.newBuilder(
                URI.create("http://127.0.0.1:" + port + "/m7/api/history?scope=mine"))
                .header("X-Dev-User", "alice").build(), HttpResponse.BodyHandlers.ofString());
        assertEquals(200, response.statusCode());
        assertEquals("/api/history?scope=mine|alice", response.body());
    }

    @Test void otherModulesStillRequireAuthentication() throws Exception {
        var response = HttpClient.newHttpClient().send(HttpRequest.newBuilder(
                URI.create("http://127.0.0.1:" + port + "/api/agents")).build(), HttpResponse.BodyHandlers.ofString());
        assertEquals(401, response.statusCode());
    }

    @Test void acceptsBrowserPreflightAndPostFromM7Frontend() throws Exception {
        var client = HttpClient.newHttpClient();
        var uri = URI.create("http://127.0.0.1:" + port + "/m7/api/sources");
        var preflight = client.send(HttpRequest.newBuilder(uri)
                .header("Origin", "http://localhost:5177")
                .header("Access-Control-Request-Method", "POST")
                .header("Access-Control-Request-Headers", "content-type,x-dev-user,x-dev-role")
                .method("OPTIONS", HttpRequest.BodyPublishers.noBody()).build(), HttpResponse.BodyHandlers.ofString());
        assertEquals(200, preflight.statusCode());
        assertEquals("http://localhost:5177", preflight.headers().firstValue("Access-Control-Allow-Origin").orElse(""));
        var post = client.send(HttpRequest.newBuilder(uri)
                .header("Origin", "http://localhost:5177")
                .header("Content-Type", "application/json")
                .header("X-Dev-User", "alice").header("X-Dev-Role", "ADMIN")
                .POST(HttpRequest.BodyPublishers.ofString("{}"))
                .build(), HttpResponse.BodyHandlers.ofString());
        assertEquals(200, post.statusCode());
    }
}
