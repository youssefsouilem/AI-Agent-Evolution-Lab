package tn.esprit.evolutionlab.m5.security;

import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import tn.esprit.evolutionlab.m5.config.M5Properties;

/** Jeton envoyé à M1 / M4 : celui de l'utilisateur pendant une requête, sinon le jeton de service configuré. */
@Component
public class TokenProvider {
    private final M5Properties props;
    private final ServiceTokenClient serviceTokens;

    public TokenProvider(M5Properties props, ServiceTokenClient serviceTokens) {
        this.props = props;
        this.serviceTokens = serviceTokens;
    }

    /** Jeton utilisé par le fil courant quand il n'y a pas de requête (étude en arrière-plan). */
    private static final ThreadLocal<String> CURRENT = new ThreadLocal<>();

    public void useForThisThread(String bearer) {
        if (bearer == null) CURRENT.remove(); else CURRENT.set(bearer);
    }

    public void clearForThisThread() {
        CURRENT.remove();
    }

    /** Valeur complète de l'en-tête Authorization, ou null s'il n'y en a pas. */
    public String bearer() {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth instanceof JwtAuthenticationToken jt) return "Bearer " + jt.getToken().getTokenValue();
        if (CURRENT.get() != null) return CURRENT.get();      // jeton de l'utilisateur de l'étude
        if (props.serviceToken() != null && !props.serviceToken().isBlank()) return "Bearer " + props.serviceToken();
        String t = serviceTokens.token();          // client "m5-service" de Keycloak (client_credentials)
        return t == null ? null : "Bearer " + t;
    }
}
