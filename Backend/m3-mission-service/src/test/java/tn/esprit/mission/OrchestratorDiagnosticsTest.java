package tn.esprit.mission;

import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.mission.service.OrchestratorClient;
import static org.junit.jupiter.api.Assertions.*;

class OrchestratorDiagnosticsTest {
    @Test void reportsDistinctCausesWithoutExposingUpstreamDetails() throws Exception {
        for(var scenario:Map.of("ROUTER_PROVIDER_QUOTA","crédits","ROUTER_INVALID_PLAN","plan invalide","ROUTER_MODEL_UNAVAILABLE","modèle" ).entrySet()) {
            var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
            server.createContext("/api/orchestrator/design",exchange -> {
                byte[] bytes=("{\"detail\":{\"code\":\""+scenario.getKey()+"\",\"message\":\"private-provider-secret\"}}").getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().set("Content-Type","application/json");exchange.sendResponseHeaders(502,bytes.length);
                exchange.getResponseBody().write(bytes);exchange.close();
            });server.start();
            try {
                var client=new OrchestratorClient(RestClient.builder(),"http://127.0.0.1:"+server.getAddress().getPort(),true,"");
                var failure=assertThrows(ResponseStatusException.class,()->client.design(Map.of()));
                assertTrue(failure.getReason().contains(scenario.getValue()));assertFalse(failure.getReason().contains("private-provider-secret"));
            } finally {server.stop(0);}
        }
    }
    @Test void busyEngineIsAConflictNotAnAiProviderFailure() throws Exception {
        var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        server.createContext("/api/orchestrator/design",exchange -> {exchange.sendResponseHeaders(409,-1);exchange.close();});server.start();
        try {
            var client=new OrchestratorClient(RestClient.builder(),"http://127.0.0.1:"+server.getAddress().getPort(),true,"");
            var failure=assertThrows(ResponseStatusException.class,()->client.design(Map.of()));assertEquals(409,failure.getStatusCode().value());
        } finally {server.stop(0);}
    }
}
