package tn.esprit.mission.client;

import feign.RequestInterceptor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

// Scoped to AgentClient: not component-scanned as a global configuration.
public class AgentClientConfiguration {
    @Bean
    public RequestInterceptor authorization(@Value("${m1.bearer-token:}") String token) {
        return request -> {
            if (request.headers().keySet().stream().anyMatch(name -> name.equalsIgnoreCase("Authorization"))) return;
            // Transmettre uniquement le JWT authentifié, jamais un en-tête utilisateur non vérifié.
            var authentication = SecurityContextHolder.getContext().getAuthentication();
            if (authentication instanceof JwtAuthenticationToken jwt && jwt.isAuthenticated()) {
                request.header("Authorization", "Bearer " + jwt.getToken().getTokenValue());
            } else if (token != null && !token.isBlank()) {
                // Repli existant pour les traitements sans utilisateur (jeton technique configuré).
                request.header("Authorization", "Bearer " + token);
            }
        };
    }
}
