package tn.esprit.mission;

import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.web.client.RestClient;
import tn.esprit.mission.config.OrchestratorHealthIndicator;
import static org.junit.jupiter.api.Assertions.*;

class OrchestratorHealthIndicatorTest {
    @ParameterizedTest
    @CsvSource({"UP,200,UP", "DOWN,200,DOWN", "UP,503,DOWN", "INVALID,200,DOWN"})
    void reportsActualEngineHealth(String state, int code, String expected) throws Exception {
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/health", exchange -> {
            byte[] body = ("{\"status\":\"" + state + "\"}").getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(code, body.length);
            try (var output = exchange.getResponseBody()) { output.write(body); }
        });
        server.start();
        try {
            var indicator = new OrchestratorHealthIndicator(RestClient.builder(),
                "http://127.0.0.1:" + server.getAddress().getPort());
            assertEquals(expected, indicator.health().getStatus().getCode());
        } finally { server.stop(0); }
    }
}
