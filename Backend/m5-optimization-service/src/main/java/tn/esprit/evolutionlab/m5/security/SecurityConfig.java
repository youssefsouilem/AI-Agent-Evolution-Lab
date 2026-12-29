package tn.esprit.evolutionlab.m5.security;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.web.servlet.HandlerExceptionResolver;

@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    @Bean
    SecurityFilterChain filterChain(HttpSecurity http,
                                    @Qualifier("handlerExceptionResolver") HandlerExceptionResolver errors) throws Exception {
        // 401 = pas de jeton ou jeton invalide ; 403 = jeton valide mais rôle insuffisant.
        // Les deux erreurs sont envoyées à ApiExceptionHandler, pour avoir le même format que les autres (Problem Details).
        AuthenticationEntryPoint on401 = (request, response, e) -> errors.resolveException(request, response, null, e);
        AccessDeniedHandler on403 = (request, response, e) -> errors.resolveException(request, response, null, e);

        http.csrf(c -> c.disable())
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(a -> a
                    // Relire la configuration centralisée : réservé à l'administrateur
                    .requestMatchers(HttpMethod.POST, "/actuator/refresh").hasRole("ADMIN")
                    .requestMatchers("/actuator/**").permitAll()
                    // Message de l'atelier Config Server (aucune donnée sensible)
                    .requestMatchers(HttpMethod.GET, "/welcome").permitAll()
                    // Documentation Swagger, ouverte pour pouvoir tester avec le bouton "Authorize"
                    .requestMatchers("/swagger-ui/**", "/swagger-ui.html", "/v3/api-docs/**").permitAll()
                    // Routes administrateur : rôle ADMIN (vérifié aussi par @PreAuthorize dans le contrôleur)
                    .requestMatchers("/api/optimizations/stats", "/api/optimizations/health", "/api/optimizations/outbox").hasRole("ADMIN")
                    // Toutes les autres routes de M5 : rôle USER ou ADMIN
                    .requestMatchers("/api/optimizations", "/api/optimizations/**").hasAnyRole("USER", "ADMIN")
                    .anyRequest().authenticated())
            .exceptionHandling(e -> e.authenticationEntryPoint(on401).accessDeniedHandler(on403));
        http.oauth2ResourceServer(o -> o.authenticationEntryPoint(on401).accessDeniedHandler(on403).jwt(j -> j.jwtAuthenticationConverter(keycloakConverter())));
        return http.build();
    }

    /** Transforme les rôles Keycloak (realm_access.roles) en rôles Spring (ROLE_ADMIN, ROLE_USER). */
    private JwtAuthenticationConverter keycloakConverter() {
        JwtAuthenticationConverter c = new JwtAuthenticationConverter();
        c.setJwtGrantedAuthoritiesConverter(jwt -> CurrentUser.realmRoles(jwt).stream()
                .map(r -> new SimpleGrantedAuthority("ROLE_" + r.toUpperCase()))
                .map(a -> (org.springframework.security.core.GrantedAuthority) a)
                .toList());
        return c;
    }
}
