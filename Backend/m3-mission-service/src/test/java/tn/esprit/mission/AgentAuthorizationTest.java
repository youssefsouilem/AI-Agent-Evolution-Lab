package tn.esprit.mission;

import feign.RequestTemplate;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import tn.esprit.mission.client.AgentClientConfiguration;
import tn.esprit.mission.config.OpenApiConfig;
import static org.junit.jupiter.api.Assertions.*;

class AgentAuthorizationTest {
    @AfterEach
    void clearIdentity() { SecurityContextHolder.clearContext(); }

    void identify(String value) {
        var jwt = Jwt.withTokenValue(value).header("alg", "RS256").subject("alice").build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt, List.of()));
    }

    @Test
    void forwardsCurrentIdentityToAllCatalogueRoutesInsteadOfTechnicalIdentity() {
        identify("alice-jwt");
        var interceptor = new AgentClientConfiguration().authorization("technical-jwt");
        for (String path : List.of("/api/agents", "/api/agents/42", "/api/agents/42/versions")) {
            var request = new RequestTemplate();
            request.uri(path);
            interceptor.apply(request);
            assertEquals(List.of("Bearer alice-jwt"), List.copyOf(request.headers().get("Authorization")));
        }
        // Une seconde identité ne doit pas réutiliser le jeton du premier utilisateur.
        identify("bob-jwt");
        var request = new RequestTemplate();
        interceptor.apply(request);
        assertEquals(List.of("Bearer bob-jwt"), List.copyOf(request.headers().get("Authorization")));
    }

    @Test
    void keepsExplicitAuthorizationAndSupportsConfiguredTechnicalTokenOnlyWithoutCaller() {
        var interceptor = new AgentClientConfiguration().authorization("technical-jwt");
        var explicit = new RequestTemplate();
        explicit.header("Authorization", "Bearer explicit-jwt");
        identify("alice-jwt");
        interceptor.apply(explicit);
        assertEquals(List.of("Bearer explicit-jwt"), List.copyOf(explicit.headers().get("Authorization")));
        SecurityContextHolder.clearContext();
        var technical = new RequestTemplate();
        interceptor.apply(technical);
        assertEquals(List.of("Bearer technical-jwt"), List.copyOf(technical.headers().get("Authorization")));
        var anonymous = new RequestTemplate();
        new AgentClientConfiguration().authorization("").apply(anonymous);
        assertFalse(anonymous.headers().containsKey("Authorization"));
    }

    @Test
    void swaggerDocumentsBearerAuthentication() {
        var api = new OpenApiConfig().missionApi("http://localhost:8180/realms/ai-lab");
        assertEquals("bearer", api.getComponents().getSecuritySchemes().get("keycloakBearer").getScheme());
        assertTrue(api.getSecurity().get(0).containsKey("keycloakBearer"));
        assertEquals("http://localhost:8180/realms/ai-lab/protocol/openid-connect/auth",
            api.getComponents().getSecuritySchemes().get("keycloakLogin").getFlows().getAuthorizationCode().getAuthorizationUrl());
        assertTrue(api.getSecurity().get(1).containsKey("keycloakLogin"));
    }
}
