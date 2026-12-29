package tn.esprit.evolutionlab.m5.config;

import feign.RequestInterceptor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tn.esprit.evolutionlab.m5.security.TokenProvider;

/**
 * Chaque appel Feign vers M1 ou M4 transporte le jeton Keycloak :
 * celui de l'utilisateur pendant une requête, sinon le jeton de service (optimisation en arrière-plan).
 */
@Configuration
public class FeignConfig {
    @Bean
    RequestInterceptor bearerTokenInterceptor(TokenProvider tokens) {
        return template -> {
            String bearer = tokens.bearer();
            if (bearer != null) template.header("Authorization", bearer);
        };
    }
}
