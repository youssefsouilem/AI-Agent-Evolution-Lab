package tn.esprit.gateway;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = "eureka.client.enabled=false")
class GatewayRoutingTest {
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final HttpServer UPSTREAM = startUpstream();
    @LocalServerPort int port;

    private static HttpServer startUpstream() {
        try {
            var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            server.createContext("/", exchange -> {
                byte[] bytes = JSON.writeValueAsBytes(Map.of(
                    "path", exchange.getRequestURI().toString(),
                    "method", exchange.getRequestMethod(),
                    "authorization", String.valueOf(exchange.getRequestHeaders().getFirst("Authorization")),
                    "body", new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8)));
                exchange.getResponseHeaders().set("Content-Type", "application/json");
                exchange.sendResponseHeaders(exchange.getRequestURI().getPath().endsWith("/absent") ? 404 : 200, bytes.length);
                try (var output = exchange.getResponseBody()) { output.write(bytes); }
            });
            server.start();
            return server;
        } catch (Exception error) { throw new IllegalStateException(error); }
    }

    @DynamicPropertySource
    static void discovery(DynamicPropertyRegistry properties) {
        properties.add("spring.cloud.discovery.client.simple.instances.m3-mission-service[0].uri",
            () -> "http://127.0.0.1:" + UPSTREAM.getAddress().getPort());
    }

    @AfterAll static void stopUpstream() { UPSTREAM.stop(0); }

    private HttpResponse<String> send(HttpRequest.Builder request) throws Exception {
        return HttpClient.newHttpClient().send(request.build(), HttpResponse.BodyHandlers.ofString());
    }

    @Test void resolvesServiceAndStripsOnlyGatewayPrefix() throws Exception {
        var response = send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/m3/api/missions?size=5")));
        assertEquals(200, response.statusCode());
        assertEquals("/api/missions?size=5", JSON.readTree(response.body()).path("path").asText());
    }

    @Test void forwardsPostBodyAndAuthenticationWithoutChangingThem() throws Exception {
        String body = "{\"name\":\"Gateway test\"}";
        var response = send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/m3/api/missions"))
            .header("Content-Type", "application/json").header("Authorization", "Bearer test-token")
            .POST(HttpRequest.BodyPublishers.ofString(body)));
        assertEquals(200, response.statusCode());
        JsonNode received = JSON.readTree(response.body());
        assertEquals(body, received.path("body").asText());
        assertEquals("POST", received.path("method").asText());
        assertEquals("Bearer test-token", received.path("authorization").asText());
    }

    @Test void preservesUpstreamErrorStatus() throws Exception {
        var response = send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/m3/api/missions/absent")));
        assertEquals(404, response.statusCode());
    }
}
