package tn.esprit.evolutionlab.m5.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import tn.esprit.evolutionlab.m5.config.M5Properties;

@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    @Bean
    SecurityFilterChain filterChain(HttpSecurity http, M5Properties props) throws Exception {
        http.csrf(c -> c.disable())
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(a -> a
                    .requestMatchers("/actuator/**").permitAll()
                    // Documentation Swagger, ouverte pour pouvoir tester avec le bouton "Authorize"
                    .requestMatchers("/swagger-ui/**", "/swagger-ui.html", "/v3/api-docs/**").permitAll()
                    // Routes administrateur : rôle ADMIN (vérifié aussi par @PreAuthorize dans le contrôleur)
                    .requestMatchers("/api/optimizations/stats", "/api/optimizations/health", "/api/optimizations/outbox").hasRole("ADMIN")
                    // Toutes les autres routes de M5 : rôle USER ou ADMIN
                    .requestMatchers("/api/optimizations", "/api/optimizations/**").hasAnyRole("USER", "ADMIN")
                    .anyRequest().authenticated())
            .exceptionHandling(e -> e.authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)));
        // 401 = pas de jeton ou jeton invalide ; 403 = jeton valide mais rôle insuffisant
        http.oauth2ResourceServer(o -> o.jwt(j -> j.jwtAuthenticationConverter(keycloakConverter())));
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
