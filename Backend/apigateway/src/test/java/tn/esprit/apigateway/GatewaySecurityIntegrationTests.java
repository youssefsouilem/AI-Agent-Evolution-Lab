package tn.esprit.apigateway;

import java.time.Instant;
import java.util.Map;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webtestclient.autoconfigure.AutoConfigureWebTestClient;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpHeaders;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Mono;
import reactor.netty.DisposableServer;
import reactor.netty.http.server.HttpServer;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "spring.profiles.active=prod",
                "KEYCLOAK_ISSUER_URI=http://localhost:8180/realms/ai-lab",
                "eureka.client.enabled=false",
                "management.endpoints.web.exposure.include=health"
        }
)
@AutoConfigureWebTestClient
@Import(GatewaySecurityIntegrationTests.JwtTestConfiguration.class)
class GatewaySecurityIntegrationTests {
    private static final DisposableServer STUB = HttpServer.create()
            .port(0)
            .handle((request, response) -> response
                    .header("X-Total-Count", "1")
                    .header(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "http://downstream.invalid")
                    .header(HttpHeaders.ACCESS_CONTROL_ALLOW_CREDENTIALS, "true")
                    .sendString(Mono.justOrEmpty(request.requestHeaders().get(HttpHeaders.AUTHORIZATION))))
            .bindNow();

    @Autowired
    private WebTestClient webTestClient;

    @DynamicPropertySource
    static void discoveryProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.cloud.discovery.client.simple.instances.agent-service[0].uri",
                () -> "http://localhost:" + STUB.port());
    }

    @AfterAll
    static void stopStub() {
        STUB.disposeNow();
    }

    @Test
    void protectedRouteWithoutTokenReturnsProjectJsonError() {
        webTestClient.get().uri("/api/agents")
                .exchange()
                .expectStatus().isUnauthorized()
                .expectHeader().contentTypeCompatibleWith("application/json")
                .expectBody()
                .jsonPath("$.status").isEqualTo(401)
                .jsonPath("$.errorCode").isEqualTo("UNAUTHENTICATED")
                .jsonPath("$.message").isEqualTo("Authentification requise.")
                .jsonPath("$.path").isEqualTo("/api/agents")
                .jsonPath("$.timestamp").exists();
    }

    @Test
    void userRoleCannotAccessAdminRoute() {
        webTestClient.get().uri("/api/admin/check")
                .header(HttpHeaders.AUTHORIZATION, "Bearer user-token")
                .exchange()
                .expectStatus().isForbidden()
                .expectBody()
                .jsonPath("$.errorCode").isEqualTo("ACCESS_DENIED")
                .jsonPath("$.message").isEqualTo("Accès interdit.");
    }

    @Test
    void adminRolePassesAndAuthorizationHeaderIsForwardedUnchanged() {
        webTestClient.get().uri("/api/admin/check")
                .header(HttpHeaders.AUTHORIZATION, "Bearer admin-token")
                .exchange()
                .expectStatus().isOk()
                .expectBody(String.class).isEqualTo("Bearer admin-token");
    }

    @Test
    void corsPreflightReturnsOnlyOneAllowOriginHeader() {
        var result = webTestClient.options().uri("/api/agents")
                .header(HttpHeaders.ORIGIN, "http://localhost:5173")
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET")
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "Authorization,Content-Type")
                .exchange()
                .expectStatus().isOk()
                .expectHeader().valueEquals(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "http://localhost:5173")
                .returnResult(Void.class);

        assertThat(result.getResponseHeaders().get(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN)).hasSize(1);
    }

    @Test
    void downstreamCorsHeadersAreDeduplicatedAtTheGateway() {
        var result = webTestClient.get().uri("/api/agents")
                .header(HttpHeaders.ORIGIN, "http://localhost:5173")
                .header(HttpHeaders.AUTHORIZATION, "Bearer admin-token")
                .exchange()
                .expectStatus().isOk()
                .returnResult(String.class);

        assertThat(result.getResponseHeaders().get(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN))
                .containsExactly("http://localhost:5173");
        assertThat(result.getResponseHeaders().get(HttpHeaders.ACCESS_CONTROL_ALLOW_CREDENTIALS))
                .containsExactly("true");
    }

    @TestConfiguration
    static class JwtTestConfiguration {
        @Bean
        @Primary
        ReactiveJwtDecoder testJwtDecoder() {
            return token -> {
                var roles = token.equals("admin-token") ? java.util.List.of("user", "admin") : java.util.List.of("user");
                return Mono.just(Jwt.withTokenValue(token)
                        .header("alg", "none")
                        .issuer("http://localhost:8180/realms/ai-lab")
                        .subject("test-user")
                        .issuedAt(Instant.now())
                        .expiresAt(Instant.now().plusSeconds(300))
                        .claim("realm_access", Map.of("roles", roles))
                        .build());
            };
        }
    }
}
