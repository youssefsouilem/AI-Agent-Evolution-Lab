package com.aiagentlab.benchmark.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Collections;
import java.util.Enumeration;
import java.util.LinkedHashSet;
import java.util.Set;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Quand un jeton Keycloak est présent, M4 prend l'identité dans le jeton (nom d'utilisateur et rôle) et ignore
 * les en-têtes X-User / X-Role envoyés par l'appelant : personne ne peut se faire passer pour un administrateur.
 * Les contrôleurs continuent de lire X-User / X-Role sans aucun changement.
 */
public class JwtIdentityFilter extends OncePerRequestFilter {

    private static final String HEADER_USER = "X-User";
    private static final String HEADER_ROLE = "X-Role";

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth instanceof JwtAuthenticationToken token) {
            String user = token.getToken().getClaimAsString("preferred_username");
            if (user == null || user.isBlank()) {
                user = token.getName();
            }
            boolean admin = auth.getAuthorities().stream().anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
            chain.doFilter(new IdentityRequest(request, user, admin ? "ADMIN" : "USER"), response);
            return;
        }
        chain.doFilter(request, response);
    }

    private static final class IdentityRequest extends HttpServletRequestWrapper {
        private final String user;
        private final String role;

        IdentityRequest(HttpServletRequest request, String user, String role) {
            super(request);
            this.user = user;
            this.role = role;
        }

        @Override
        public String getHeader(String name) {
            if (HEADER_USER.equalsIgnoreCase(name)) {
                return user;
            }
            if (HEADER_ROLE.equalsIgnoreCase(name)) {
                return role;
            }
            return super.getHeader(name);
        }

        @Override
        public Enumeration<String> getHeaders(String name) {
            if (HEADER_USER.equalsIgnoreCase(name)) {
                return Collections.enumeration(Collections.singletonList(user));
            }
            if (HEADER_ROLE.equalsIgnoreCase(name)) {
                return Collections.enumeration(Collections.singletonList(role));
            }
            return super.getHeaders(name);
        }

        @Override
        public Enumeration<String> getHeaderNames() {
            Set<String> names = new LinkedHashSet<>(Collections.list(super.getHeaderNames()));
            names.add(HEADER_USER);
            names.add(HEADER_ROLE);
            return Collections.enumeration(names);
        }
    }
}
