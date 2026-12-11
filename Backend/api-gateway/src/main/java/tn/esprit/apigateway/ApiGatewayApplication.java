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
                // M1 - Agents
                .route("m1-agent", r -> r.path("/api/agents", "/api/agents/**")
                        .uri("lb://m1-agent-service"))
                // M2 - Sécurité MCP (outils)
                .route("m2-mcp-security", r -> r.path("/api/tools", "/api/tools/**")
                        .uri("lb://m2-mcp-security-service"))
                // M3 - Missions
                .route("m3-mission", r -> r.path("/api/missions", "/api/missions/**")
                        .uri("lb://m3-mission-service"))
                // M4 - Benchmarks
                .route("m4-benchmark", r -> r.path("/api/benchmarks", "/api/benchmarks/**")
                        .uri("lb://m4-benchmark-service"))
                // M5 - Optimisation
                .route("m5-optimization", r -> r.path("/api/optimizations", "/api/optimizations/**")
                        .uri("lb://m5-optimization-service"))
                // M6 - Anomalies
                .route("m6-anomaly", r -> r.path("/api/anomalies", "/api/anomalies/**")
                        .uri("lb://m6-anomaly-service"))
                // M7 - Journal des événements
                .route("m7-event-logging", r -> r.path("/api/events", "/api/events/**")
                        .uri("lb://m7-event-logging-service"))
                .build();
    }

}
