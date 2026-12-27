package tn.esprit.apigateway;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authorization.AuthorizationDecision;
import reactor.core.publisher.Mono;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.web.server.SecurityWebFilterChain;

@Configuration
@EnableWebFluxSecurity
public class SecurityConfig {

    @Bean
    public SecurityWebFilterChain securityWebFilterChain(ServerHttpSecurity http,
            @Value("${m7.local-access:false}") boolean m7LocalAccess) {
        return http
                .csrf(ServerHttpSecurity.CsrfSpec::disable)
                .cors(Customizer.withDefaults())
                .authorizeExchange(exchange -> {
                    exchange.pathMatchers("/eureka/**").permitAll()
                            .pathMatchers("/swagger-ui.html", "/swagger-ui/**", "/webjars/**",
                                    "/v3/api-docs/**", "/docs/**").permitAll()
                            .pathMatchers(HttpMethod.OPTIONS, "/**").permitAll();
                    if (m7LocalAccess) {
                        // Exception locale M7 uniquement. Les autres routes restent authentifiées.
                        exchange.pathMatchers("/m7/**").access((authentication, context) -> {
                            var remote = context.getExchange().getRequest().getRemoteAddress();
                            boolean loopback = remote != null && remote.getAddress() != null
                                    && remote.getAddress().isLoopbackAddress();
                            return Mono.just(new AuthorizationDecision(loopback));
                        });
                    }
                    exchange.anyExchange().authenticated();
                })
                .oauth2ResourceServer(oauth -> oauth.jwt(Customizer.withDefaults()))
                .build();
    }
}
