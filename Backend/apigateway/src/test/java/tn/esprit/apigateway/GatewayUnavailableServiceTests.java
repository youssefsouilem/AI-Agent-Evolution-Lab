package tn.esprit.apigateway;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webtestclient.autoconfigure.AutoConfigureWebTestClient;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder;
import org.springframework.context.annotation.Primary;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Mono;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "spring.profiles.active=prod",
                "KEYCLOAK_ISSUER_URI=http://localhost:8180/realms/ai-lab",
                "eureka.client.enabled=false"
        }
)
@AutoConfigureWebTestClient
@Import(GatewayUnavailableServiceTests.JwtTestConfiguration.class)
class GatewayUnavailableServiceTests {
    @Autowired
    private WebTestClient webTestClient;

    @Test
    void routeWithoutRegisteredServiceReturnsJson503() {
        webTestClient.get().uri("/api/agents")
                .header(HttpHeaders.AUTHORIZATION, "Bearer admin-token")
                .exchange()
                .expectStatus().isEqualTo(503)
                .expectHeader().contentTypeCompatibleWith("application/json")
                .expectBody()
                .jsonPath("$.timestamp").exists()
                .jsonPath("$.status").isEqualTo(503)
                .jsonPath("$.error").isEqualTo("Service Unavailable")
                .jsonPath("$.errorCode").isEqualTo("SERVICE_UNAVAILABLE")
                .jsonPath("$.message").isEqualTo("Service temporairement indisponible.")
                .jsonPath("$.path").isEqualTo("/api/agents");
    }

    @TestConfiguration
    static class JwtTestConfiguration {
        @Bean
        @Primary
        ReactiveJwtDecoder testJwtDecoder() {
            return token -> Mono.just(Jwt.withTokenValue(token)
                    .header("alg", "none")
                    .issuer("http://localhost:8180/realms/ai-lab")
                    .subject("test-admin")
                    .issuedAt(Instant.now())
                    .expiresAt(Instant.now().plusSeconds(300))
                    .claim("realm_access", Map.of("roles", List.of("admin")))
                    .build());
        }
    }
}
