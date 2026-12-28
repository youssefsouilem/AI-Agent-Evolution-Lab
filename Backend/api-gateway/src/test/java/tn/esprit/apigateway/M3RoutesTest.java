package tn.esprit.apigateway;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.cloud.gateway.route.Route;
import org.springframework.cloud.gateway.handler.predicate.PathRoutePredicateFactory;
import org.springframework.cloud.gateway.filter.factory.StripPrefixGatewayFilterFactory;
import org.springframework.cloud.gateway.filter.factory.SetPathGatewayFilterFactory;
import org.springframework.cloud.gateway.filter.factory.PreserveHostHeaderGatewayFilterFactory;
import org.springframework.cloud.gateway.route.builder.RouteLocatorBuilder;
import org.springframework.context.support.StaticApplicationContext;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import reactor.core.publisher.Mono;

import static org.junit.jupiter.api.Assertions.*;

class M3RoutesTest {
    private List<Route> routes() {
        var context = new StaticApplicationContext();
        context.getBeanFactory().registerSingleton("pathRoutePredicateFactory", new PathRoutePredicateFactory());
        context.getBeanFactory().registerSingleton("stripPrefixGatewayFilterFactory", new StripPrefixGatewayFilterFactory());
        context.getBeanFactory().registerSingleton("setPathGatewayFilterFactory", new SetPathGatewayFilterFactory());
        context.getBeanFactory().registerSingleton("preserveHostHeaderGatewayFilterFactory",
                new PreserveHostHeaderGatewayFilterFactory());
        return new ApiGatewayApplication()
                .gatewayRoutes(new RouteLocatorBuilder(context))
                .getRoutes().collectList().block();
    }

    private boolean matches(Route route, String path) {
        var exchange = MockServerWebExchange.from(MockServerHttpRequest.get(path));
        return Boolean.TRUE.equals(Mono.from(route.getPredicate().apply(exchange)).block());
    }

    @Test
    void allM3EndpointsResolveToM3WithoutChangingTheirPaths() {
        Route m3 = routes().stream().filter(r -> r.getId().equals("m3-mission"))
                .findFirst().orElseThrow();
        assertEquals("lb://m3-mission-service", m3.getUri().toString());
        assertTrue(m3.getFilters().isEmpty(), "Les chemins M3 doivent rester inchanges");
        for (String path : List.of("/api/missions", "/api/missions/1/workflow",
                "/api/missions/1/execute", "/api/missions/1/proposals",
                "/api/executions", "/api/executions/1", "/api/executions/1/resume",
                "/api/executions/1/attempts", "/api/orchestration-settings",
                "/api/orchestration-settings/1", "/api/monitoring", "/api/monitoring/check")) {
            assertTrue(matches(m3, path), path);
        }
        assertFalse(matches(m3, "/api/agents"));
        assertFalse(matches(m3, "/api/anomalies"));
    }

    @Test
    void otherServicesKeepTheirOwnRoutes() {
        var routes = routes();
        assertEquals(routes.size(), routes.stream().map(Route::getId).distinct().count(), "Identifiants de routes uniques");
        for (String[] target : List.of(
                new String[]{"/api/agents/1", "agent-service"},
                new String[]{"/api/tools/1", "m2-mcp-security-service"},
                new String[]{"/api/tool-connections/1/discover", "m2-mcp-security-service"},
                new String[]{"/api/connectors", "m2-mcp-security-service"},
                new String[]{"/api/policies/1", "m2-mcp-security-service"},
                new String[]{"/api/benchmarks/1", "m4-benchmark-service"},
                new String[]{"/api/optimizations/1", "m5-optimization-service"},
                new String[]{"/api/anomalies/1", "AnomalyDetection"},
                new String[]{"/api/anomaly-checks/1", "AnomalyDetection"},
                new String[]{"/api/anomaly-engine/health", "AnomalyDetection"},
                new String[]{"/api/alerts/1", "AnomalyDetection"},
                new String[]{"/api/model-versions", "AnomalyDetection"},
                new String[]{"/api/events/1", "http://localhost:8087"})) {
            var matching = routes.stream().filter(r -> matches(r, target[0])).toList();
            assertEquals(1, matching.size(), target[0]);
            assertEquals(target[1].contains("://") ? target[1] : "lb://" + target[1],
                    matching.get(0).getUri().toString());
        }
    }

    @Test
    void prefixesSeparateM1AndM3Executions() {
        var routes = routes();
        for (String[] target : List.of(new String[]{"/m3/api/executions/7", "lb://m3-mission-service"},
                new String[]{"/m1/api/executions/7", "lb://agent-service"},
                new String[]{"/api/me", "lb://agent-service"},
                new String[]{"/api/admin/users", "lb://agent-service"})) {
            var matching = routes.stream().filter(r -> matches(r, target[0])).toList();
            assertEquals(1, matching.size(), target[0]);
            assertEquals(target[1], matching.get(0).getUri().toString());
        }
    }
}
