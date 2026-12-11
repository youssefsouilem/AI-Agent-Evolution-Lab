package com.aiagentlab.benchmark.web;

/**
 * Rôle de l'appelant. Pour l'instant il vient de l'en-tête X-Role (USER ou ADMIN) ;
 * plus tard la Gateway le déduira du jeton Keycloak (JWT) et M4 lira ce jeton.
 */
public final class Roles {

    public static final String HEADER_USER = "X-User";
    public static final String HEADER_ROLE = "X-Role";

    private Roles() {
    }

    public static boolean isAdmin(String role) {
        return role != null && role.equalsIgnoreCase("ADMIN");
    }

    public static void requireAdmin(String role) {
        if (!isAdmin(role)) {
            throw ApiException.forbidden("Action réservée à l'administrateur");
        }
    }
}
