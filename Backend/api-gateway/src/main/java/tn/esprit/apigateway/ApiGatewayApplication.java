package tn.esprit.apigateway;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.cloud.gateway.route.builder.RouteLocatorBuilder;
import org.springframework.context.annotation.Bean;

@EnableDiscoveryClient
@SpringBootApplication
public class ApiGatewayApplication {

    public static void main(String[] args) {
        SpringApplication.run(ApiGatewayApplication.class, args);
    }

    @Bean
    public RouteLocator gatewayRoutes(RouteLocatorBuilder builder) {
        return builder.routes()
                // Préfixes sans ambiguïté, en particulier pour /api/executions.
                .route("m3-prefixed", r -> r.path("/m3/**")
                        .filters(f -> f.stripPrefix(1)).uri("lb://m3-mission-service"))
                .route("m1-prefixed", r -> r.path("/m1/**")
                        .filters(f -> f.stripPrefix(1)).uri("lb://agent-service"))
                // M1 - Agents
                .route("m1-agent", r -> r.path("/api/agents", "/api/agents/**", "/api/me", "/api/llm/**", "/api/admin/**")
                        .uri("lb://agent-service"))
                // M2 - Sécurité MCP (outils)
                .route("m2-mcp-security", r -> r.path("/api/tools", "/api/tools/**",
                                "/api/tool-connections", "/api/tool-connections/**",
                                "/api/connectors", "/api/connectors/**",
                                "/api/policies", "/api/policies/**")
                        .uri("lb://m2-mcp-security-service"))
                // M3 - Missions
                .route("m3-mission", r -> r.path(
                                "/api/missions", "/api/missions/**",
                                "/api/executions", "/api/executions/**",
                                "/api/orchestration-settings", "/api/orchestration-settings/**",
                                "/api/monitoring", "/api/monitoring/**")
                        .uri("lb://m3-mission-service"))
                // M4 - Benchmarks
                .route("m4-benchmark", r -> r.path("/api/benchmarks", "/api/benchmarks/**", "/api/evaluations")
                        .uri("lb://m4-benchmark-service"))
            // M4 - Sécurité, tests de sécurité et demandes
                .route("m4-safety", r -> r.path("/api/safety-tests", "/api/safety-tests/**",
                      "/api/safety-results", "/api/requests", "/api/requests/**")
                       .uri("lb://m4-benchmark-service"))
                // M5 - Optimisation
                .route("m5-optimization", r -> r.path("/api/optimizations", "/api/optimizations/**")
                        .uri("lb://m5-optimization-service"))
                // M6 - Anomalies
                .route("m6-anomaly", r -> r.path("/api/anomalies", "/api/anomalies/**",
                        "/api/anomaly-checks", "/api/anomaly-checks/**", "/api/alerts", "/api/alerts/**",
                        "/api/model-versions", "/api/model-versions/**", "/api/anomaly-engine/**")
                        .uri("lb://AnomalyDetection"))
                // M7 - Analyse : préfixe isolé pour éviter les collisions /api/history et /api/alerts.
                .route("m7-analytics", r -> r.path("/m7/**")
                        .filters(f -> f.stripPrefix(1))
                        .uri("lb://m7-analytics-service"))
                // Ancien service de journalisation conservé pour l'équipe.
                // M7 - Journal des événements
                .route("m7-event-logging", r -> r.path("/api/events", "/api/events/**")
                        .uri("http://localhost:8087"))   // M7 is not a Eureka client

                // Swagger: OpenAPI docs of each service, read through the gateway
                // (/docs/m1 -> agent-service /v3/api-docs). PreserveHostHeader makes the
                // services advertise http://localhost:8089 as server URL, so "Try it out"
                // goes through the gateway too.
                .route("docs-m1", r -> r.path("/docs/m1")
                        .filters(f -> f.setPath("/v3/api-docs").preserveHostHeader())
                        .uri("lb://agent-service"))
                .route("docs-m2", r -> r.path("/docs/m2")
                        .filters(f -> f.setPath("/v3/api-docs").preserveHostHeader())
                        .uri("lb://m2-mcp-security-service"))
                .route("docs-m3", r -> r.path("/docs/m3")
                        .filters(f -> f.setPath("/v3/api-docs").preserveHostHeader())
                        .uri("lb://m3-mission-service"))
                .route("docs-m4", r -> r.path("/docs/m4")
                        .filters(f -> f.setPath("/v3/api-docs").preserveHostHeader())
                        .uri("lb://m4-benchmark-service"))
                .route("docs-m5", r -> r.path("/docs/m5")
                        .filters(f -> f.setPath("/v3/api-docs").preserveHostHeader())
                        .uri("lb://m5-optimization-service"))
                .route("docs-m6", r -> r.path("/docs/m6")
                        .filters(f -> f.setPath("/v3/api-docs").preserveHostHeader())
                        .uri("lb://AnomalyDetection"))
                .route("docs-m7", r -> r.path("/docs/m7")
                        .filters(f -> f.setPath("/openapi.json"))
                        .uri("lb://m7-analytics-service"))
                .build();
    }

}
