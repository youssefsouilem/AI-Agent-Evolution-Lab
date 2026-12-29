package tn.esprit.mission.config;

import com.nimbusds.jose.JOSEObjectType;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import static org.junit.jupiter.api.Assertions.*;

/** Vérifie les vrais contrôles JWT avec un serveur de clés public local temporaire. */
class KeycloakDockerJwtTest {
    private static final String ISSUER = "http://public-keycloak.invalid/realms/ai-lab";
    private static final String AUDIENCE = "m3-mission-service";
    private HttpServer keys;
    private RSAKey signingKey;
    private JwtDecoder decoder;

    @BeforeEach void prepare() throws Exception {
        signingKey = new RSAKeyGenerator(2048).keyID("test-key").generate();
        keys = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        keys.createContext("/certs", exchange -> {
            byte[] body = new JWKSet(signingKey.toPublicJWK()).toString().getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, body.length);
            try (var output = exchange.getResponseBody()) { output.write(body); }
        });
        keys.start();
        decoder = new SecurityConfig().jwtDecoder(ISSUER, AUDIENCE,
            "http://127.0.0.1:" + keys.getAddress().getPort() + "/certs");
    }

    @AfterEach void stop() { if (keys != null) keys.stop(0); }

    private String token(String issuer, String audience, Instant expiry, RSAKey key) throws Exception {
        var claims = new JWTClaimsSet.Builder().issuer(issuer).subject("demo-user")
            .audience(audience).issueTime(Date.from(Instant.now().minusSeconds(600)))
            .expirationTime(Date.from(expiry)).build();
        var jwt = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256)
            .type(JOSEObjectType.JWT).keyID("test-key").build(), claims);
        jwt.sign(new RSASSASigner(key));
        return jwt.serialize();
    }

    @Test void acceptsValidTokenWithDifferentIssuerAndKeyAddresses() throws Exception {
        String value = token(ISSUER, AUDIENCE, Instant.now().plusSeconds(300), signingKey);
        assertEquals("demo-user", decoder.decode(value).getSubject());
    }

    @Test void rejectsAnotherIssuer() throws Exception {
        String value = token("http://other.invalid", AUDIENCE, Instant.now().plusSeconds(300), signingKey);
        assertThrows(JwtException.class, () -> decoder.decode(value));
    }

    @Test void rejectsAnotherAudience() throws Exception {
        String value = token(ISSUER, "another-service", Instant.now().plusSeconds(300), signingKey);
        assertThrows(JwtException.class, () -> decoder.decode(value));
    }

    @Test void rejectsExpiredToken() throws Exception {
        String value = token(ISSUER, AUDIENCE, Instant.now().minusSeconds(300), signingKey);
        assertThrows(JwtException.class, () -> decoder.decode(value));
    }

    @Test void rejectsInvalidSignature() throws Exception {
        RSAKey otherKey = new RSAKeyGenerator(2048).keyID("test-key").generate();
        String value = token(ISSUER, AUDIENCE, Instant.now().plusSeconds(300), otherKey);
        assertThrows(JwtException.class, () -> decoder.decode(value));
    }
}
