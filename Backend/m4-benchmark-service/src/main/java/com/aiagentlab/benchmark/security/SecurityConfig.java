package com.aiagentlab.benchmark.security;

import java.util.Collection;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;

/**
 * Sécurité de M4, comme M1, M3 et M5 : jeton Keycloak (JWT) dans l'en-tête Authorization.
 *  - SECURITY_ENABLED=true  : toutes les routes exigent un jeton valide (rôle USER ou ADMIN) ;
 *                             401 = pas de jeton ou jeton invalide, 403 = rôle insuffisant.
 *  - par défaut (false)     : développement local, aucune vérification (en-têtes X-User / X-Role).
 * Le Swagger reste ouvert pour pouvoir utiliser le bouton « Authorize ».
 */
@Configuration
public class SecurityConfig {

    @Bean
    SecurityFilterChain security(HttpSecurity http, @Value("${security.enabled:false}") boolean enabled) throws Exception {
        http.csrf(c -> c.disable())
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS));
        if (!enabled) {
            return http.authorizeHttpRequests(a -> a.anyRequest().permitAll()).build();
        }
        http.authorizeHttpRequests(a -> a
                        .requestMatchers("/error", "/actuator/health", "/actuator/health/**", "/api/health").permitAll()
                        .requestMatchers("/swagger-ui/**", "/swagger-ui.html", "/v3/api-docs/**").permitAll()
                        .requestMatchers(HttpMethod.GET, "/welcome").permitAll()
                        .requestMatchers(HttpMethod.POST, "/actuator/refresh").hasRole("ADMIN")
                        .anyRequest().hasAnyRole("USER", "ADMIN"))
                .exceptionHandling(e -> e.authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
                .oauth2ResourceServer(o -> o.jwt(j -> j.jwtAuthenticationConverter(keycloakConverter())))
                .addFilterAfter(new JwtIdentityFilter(), BearerTokenAuthenticationFilter.class);
        return http.build();
    }

    /** Rôles Keycloak (realm_access.roles) -> ROLE_USER / ROLE_ADMIN. */
    private JwtAuthenticationConverter keycloakConverter() {
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(jwt -> {
            Set<GrantedAuthority> authorities = new HashSet<>();
            Object realm = jwt.getClaims().get("realm_access");
            Object roles = realm instanceof Map<?, ?> values ? values.get("roles") : null;
            if (roles instanceof Collection<?> values) {
                values.forEach(role -> {
                    String name = role.toString().toUpperCase(Locale.ROOT);
                    if (name.equals("ADMIN") || name.equals("USER")) {
                        authorities.add(new SimpleGrantedAuthority("ROLE_" + name));
                    }
                });
            }
            return authorities;
        });
        return converter;
    }

    /** Vérifie la signature du jeton avec les clés publiques de Keycloak (téléchargées au premier appel). */
    @Bean
    @ConditionalOnProperty(name = "security.enabled", havingValue = "true")
    JwtDecoder jwtDecoder(@Value("${security.issuer-uri:${KEYCLOAK_ISSUER_URI:http://localhost:8180/realms/ai-lab}}") String issuer,
                          @Value("${KEYCLOAK_JWKS_URL:}") String jwksUrl) {
        // Dans Docker, "localhost" est le conteneur lui-meme : KEYCLOAK_JWKS_URL donne alors l'adresse des cles.
        String keys = jwksUrl.isBlank() ? issuer + "/protocol/openid-connect/certs" : jwksUrl;
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withJwkSetUri(keys).build();
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(JwtValidators.createDefaultWithIssuer(issuer)));
        return decoder;
    }
}
