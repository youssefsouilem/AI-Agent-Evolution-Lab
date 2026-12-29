package com.aiagentlab.benchmark.security;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

/**
 * Identifiant Keycloak (claim "sub") de l'utilisateur de la requête en cours, ou null s'il n'y a pas de jeton.
 * M4 garde le NOM de l'utilisateur dans createdBy ; M7 range les événements par IDENTIFIANT (sub).
 * À appeler dans le thread de la requête (pas dans une tâche @Async).
 */
public final class CurrentUser {

    private CurrentUser() {
    }

    public static String subject() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth instanceof JwtAuthenticationToken token) {
            String sub = token.getToken().getSubject();
            return sub == null || sub.isBlank() ? null : sub;
        }
        return null;
    }
}
