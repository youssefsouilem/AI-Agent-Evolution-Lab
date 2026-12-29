package com.esprit.microservice.mcpsecurity.config;

import com.esprit.microservice.mcpsecurity.util.JsonUtil;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Atelier « Sécurisation d'un microservice avec Keycloak » : M2 est un OAuth2 Resource Server.
 * Les rôles Keycloak (realm_access et resource_access) deviennent ROLE_ADMIN / ROLE_USER.
 */
@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
                .csrf(csrf -> csrf.disable())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        // État du service et documentation Swagger : accès libre
                        .requestMatchers("/actuator/health/**", "/actuator/info", "/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html").permitAll()
                        // Message de l'atelier Config Server (aucune donnée sensible)
                        .requestMatchers(HttpMethod.GET, "/welcome").permitAll()
                        // Relire la configuration centralisée : réservé à l'administrateur
                        .requestMatchers(HttpMethod.POST, "/actuator/refresh").hasRole("ADMIN")
                        // Toutes les autres requêtes nécessitent un token
                        .anyRequest().authenticated())
                .exceptionHandling(e -> e
                        .accessDeniedHandler((req, res, ex) -> write(res, HttpStatus.FORBIDDEN,
                                "Vous n'avez pas le rôle nécessaire pour cette action.")))
                .oauth2ResourceServer(oauth2 -> oauth2
                        .authenticationEntryPoint((req, res, ex) -> write(res, HttpStatus.UNAUTHORIZED,
                                "Jeton absent, invalide ou expiré. Connectez-vous avec Keycloak."))
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(keycloakConverter())));
        return http.build();
    }

    /** 401 et 403 au format Problem Details, comme les autres erreurs. */
    private static void write(HttpServletResponse res, HttpStatus status, String message) throws IOException {
        Map<String, Object> problem = new LinkedHashMap<>();
        problem.put("type", "about:blank");
        problem.put("title", status.getReasonPhrase());
        problem.put("status", status.value());
        problem.put("detail", message);
        problem.put("message", message);
        res.setStatus(status.value());
        res.setContentType("application/problem+json;charset=UTF-8");
        res.getWriter().write(JsonUtil.toJson(problem));
    }

    private JwtAuthenticationConverter keycloakConverter() {
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(jwt -> {
            Set<String> roles = new HashSet<>();

            Map<String, Object> realmAccess = jwt.getClaim("realm_access");
            if (realmAccess != null && realmAccess.get("roles") instanceof Collection<?> realmRoles) {
                realmRoles.forEach(r -> roles.add(String.valueOf(r)));
            }

            Map<String, Object> resourceAccess = jwt.getClaim("resource_access");
            if (resourceAccess != null) {
                resourceAccess.values().forEach(client -> {
                    if (client instanceof Map<?, ?> m && m.get("roles") instanceof Collection<?> clientRoles) {
                        clientRoles.forEach(r -> roles.add(String.valueOf(r)));
                    }
                });
            }

            return roles.stream()
                    .<GrantedAuthority>map(r -> new SimpleGrantedAuthority("ROLE_" + r.toUpperCase()))
                    .toList();
        });
        return converter;
    }
}
