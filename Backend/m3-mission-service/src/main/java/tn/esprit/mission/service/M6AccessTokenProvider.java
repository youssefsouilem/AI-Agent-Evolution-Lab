package tn.esprit.mission.service;

import com.fasterxml.jackson.databind.JsonNode;
import java.time.Instant;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.client.RestClient;
import tn.esprit.mission.exception.MonitoringUnavailableException;

/** Jeton utilisateur pour un contrôle manuel ; compte technique pour un traitement sans session. */
@Component
public class M6AccessTokenProvider {
    private final RestClient client;
    private final String tokenUri;
    private final String clientId;
    private final String clientSecret;
    private final boolean securityEnabled;
    private String cachedToken;
    private Instant refreshAt = Instant.EPOCH;

    public M6AccessTokenProvider(RestClient.Builder builder,
        @Value("${m6.oauth2.token-uri}") String tokenUri,
        @Value("${m6.oauth2.client-id:}") String clientId,
        @Value("${m6.oauth2.client-secret:}") String clientSecret,
        @Value("${security.enabled:false}") boolean securityEnabled) {
        var factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(3000);
        factory.setReadTimeout(5000);
        this.client = builder.clone().requestFactory(factory).build();
        this.tokenUri = tokenUri;
        this.clientId = clientId;
        this.clientSecret = clientSecret;
        this.securityEnabled = securityEnabled;
    }

    public synchronized String accessToken() {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication instanceof JwtAuthenticationToken jwt && jwt.isAuthenticated()) {
            // Un jeton expiré ne doit pas conduire à une élévation vers une identité technique.
            if (jwt.getToken().getExpiresAt() != null && !jwt.getToken().getExpiresAt().isAfter(Instant.now())) {
                throw unavailable("Le jeton utilisateur a expiré. Renouvelez-le avant le contrôle M6.");
            }
            return jwt.getToken().getTokenValue();
        }
        if (clientId.isBlank() || clientSecret.isBlank()) {
            if (!securityEnabled) return null; // Développement explicitement non sécurisé uniquement.
            throw unavailable("Configurez le client technique Keycloak M6 pour les contrôles automatiques.");
        }
        if (cachedToken != null && Instant.now().isBefore(refreshAt)) return cachedToken;
        var form = new LinkedMultiValueMap<String, String>();
        form.add("grant_type", "client_credentials");
        form.add("client_id", clientId);
        form.add("client_secret", clientSecret);
        try {
            JsonNode response = client.post().uri(tokenUri).contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body(form).retrieve().body(JsonNode.class);
            if (response == null || !response.path("access_token").isTextual()
                || response.path("access_token").asText().isBlank() || response.path("expires_in").asLong() <= 0
                || !"Bearer".equalsIgnoreCase(response.path("token_type").asText())) {
                throw new IllegalStateException("Réponse OAuth2 invalide");
            }
            cachedToken = response.path("access_token").asText();
            long lifetime = response.path("expires_in").asLong();
            refreshAt = Instant.now().plusSeconds(lifetime - Math.min(30, lifetime / 2));
            return cachedToken;
        } catch (Exception error) {
            cachedToken = null;
            refreshAt = Instant.EPOCH;
            // Ne pas réexposer le corps de réponse ou les paramètres OAuth2 (secrets).
            throw unavailable("Impossible d'obtenir le jeton technique Keycloak pour M6. Le résultat reste en attente de contrôle.");
        }
    }

    private static MonitoringUnavailableException unavailable(String message) {
        return new MonitoringUnavailableException(message, null);
    }
}
