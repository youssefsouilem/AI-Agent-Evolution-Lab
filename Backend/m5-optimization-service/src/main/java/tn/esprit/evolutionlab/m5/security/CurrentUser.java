package tn.esprit.evolutionlab.m5.security;

import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/** Utilisateur de la requête : identifiant (sub du JWT), nom et rôle. */
public record CurrentUser(String id, String name, boolean admin) {

    public static CurrentUser from(Authentication auth) {
        if (auth == null) throw new IllegalStateException("Non authentifié");
        if (auth.getPrincipal() instanceof CurrentUser cu) return cu;
        if (auth instanceof JwtAuthenticationToken jt) {
            Jwt jwt = jt.getToken();
            String name = jwt.getClaimAsString("preferred_username");
            return new CurrentUser(jwt.getSubject(), name != null ? name : jwt.getSubject(), hasAdmin(jwt));
        }
        throw new IllegalStateException("Type d'authentification non géré");
    }

    /**
     * Rôles Keycloak : rôles du realm (realm_access.roles) et rôles de client (resource_access.<client>.roles).
     * Exemple : ["USER", "ADMIN"].
     */
    public static List<String> realmRoles(Jwt jwt) {
        List<String> out = new ArrayList<>();
        Object ra = jwt.getClaim("realm_access");
        if (ra instanceof Map<?, ?> m && m.get("roles") instanceof Collection<?> roles) {
            roles.forEach(r -> out.add(String.valueOf(r)));
        }
        Object res = jwt.getClaim("resource_access");
        if (res instanceof Map<?, ?> clients) {
            for (Object c : clients.values()) {
                if (c instanceof Map<?, ?> cm && cm.get("roles") instanceof Collection<?> roles) {
                    roles.forEach(r -> out.add(String.valueOf(r)));
                }
            }
        }
        return out.stream().distinct().toList();
    }

    private static boolean hasAdmin(Jwt jwt) {
        return realmRoles(jwt).stream().anyMatch(r -> r.equalsIgnoreCase("ADMIN"));
    }
}
