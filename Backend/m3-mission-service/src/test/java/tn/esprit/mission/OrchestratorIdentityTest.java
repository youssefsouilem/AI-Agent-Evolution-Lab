package tn.esprit.mission;

import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.client.RestClient;
import tn.esprit.mission.config.OrchestrationExecutorConfig;
import tn.esprit.mission.service.OrchestratorClient;
import static org.junit.jupiter.api.Assertions.*;

class OrchestratorIdentityTest {
    @Test
    void workerForwardsCallerSeparatelyFromBridgeCredentialAndDoesNotLeakToNextTask() throws Exception {
        var forwarded = new AtomicReference<String>();
        var serviceCredential = new AtomicReference<String>();
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            forwarded.set(exchange.getRequestHeaders().getFirst("X-M1-Authorization"));
            serviceCredential.set(exchange.getRequestHeaders().getFirst("Authorization"));
            byte[] body = "{}".getBytes(java.nio.charset.StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, body.length);
            try (var output = exchange.getResponseBody()) { output.write(body); }
        });
        server.start();
        var executor = new OrchestrationExecutorConfig().orchestrationExecutor();
        executor.initialize();
        try {
            var client = new OrchestratorClient(RestClient.builder(), "http://127.0.0.1:" + server.getAddress().getPort(), true, "bridge-test");
            var jwt = Jwt.withTokenValue("caller-test").header("alg", "RS256").subject("alice")
                .expiresAt(Instant.now().plusSeconds(120)).build();
            SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt, List.of()));
            executor.submit(() -> client.get(42L)).get(5, TimeUnit.SECONDS);
            assertEquals("Bearer caller-test", forwarded.get());
            assertEquals("Bearer bridge-test", serviceCredential.get());
            SecurityContextHolder.clearContext();
            executor.submit(() -> client.get(43L)).get(5, TimeUnit.SECONDS);
            assertNull(forwarded.get(), "Le second travail ne doit pas réutiliser le JWT du premier");
        } finally {
            SecurityContextHolder.clearContext();
            executor.shutdown();
            server.stop(0);
        }
    }
}
