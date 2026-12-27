package tn.esprit.evolutionlab.m5.security;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import tn.esprit.evolutionlab.m5.config.M5Properties;

import java.time.Instant;
import java.util.Map;

/**
 * Jeton de service de M5 (Keycloak, grant "client_credentials").
 * Sert aux appels vers M4 faits en arrière-plan pendant une optimisation, quand aucun utilisateur n'est connecté.
 * Le jeton est gardé en mémoire et redemandé peu avant son expiration.
 */
@Component
public class ServiceTokenClient {
    private static final Logger log = LoggerFactory.getLogger(ServiceTokenClient.class);
    private static final ParameterizedTypeReference<Map<String, Object>> MAP = new ParameterizedTypeReference<>() {};

    private final M5Properties props;
    private final String tokenUrl;
    private final RestClient rc = RestClient.create();
    private String token;
    private Instant expiresAt = Instant.EPOCH;

    public ServiceTokenClient(M5Properties props,
                              @Value("${spring.security.oauth2.resourceserver.jwt.issuer-uri:}") String issuer,
                              @Value("${m5.service-token-url:}") String tokenUrl) {
        this.props = props;
        // m5.service-token-url rempli (Docker : http://keycloak:8080/...) ; sinon calculé à partir de issuer-uri
        if (!tokenUrl.isBlank()) this.tokenUrl = tokenUrl;
        else this.tokenUrl = issuer.isBlank() ? "" : issuer + "/protocol/openid-connect/token";
    }

    /** Le jeton, ou null si aucun client de service n'est configuré ou si Keycloak ne répond pas. */
    public synchronized String token() {
        if (props.serviceClientId().isBlank() || tokenUrl.isBlank()) return null;
        if (token != null && Instant.now().isBefore(expiresAt)) return token;
        try {
            MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
            form.add("grant_type", "client_credentials");
            form.add("client_id", props.serviceClientId());
            form.add("client_secret", props.serviceClientSecret());
            Map<String, Object> res = rc.post().uri(tokenUrl).contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(form).retrieve().body(MAP);
            token = res == null ? null : (String) res.get("access_token");
            long ttl = res != null && res.get("expires_in") instanceof Number n ? n.longValue() : 60;
            expiresAt = Instant.now().plusSeconds(Math.max(10, ttl - 30));
            return token;
        } catch (Exception e) {
            log.warn("Jeton de service Keycloak impossible à obtenir : {}", e.getMessage());
            token = null;
            return null;
        }
    }
}
