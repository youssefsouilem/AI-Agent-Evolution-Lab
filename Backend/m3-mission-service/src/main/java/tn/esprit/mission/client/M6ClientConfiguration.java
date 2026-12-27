package tn.esprit.mission.client;

import feign.RequestInterceptor;
import org.springframework.context.annotation.Bean;
import tn.esprit.mission.service.M6AccessTokenProvider;

// Configuration limitée au client M6, jamais un intercepteur Feign global.
public class M6ClientConfiguration {
    @Bean
    RequestInterceptor m6Authorization(M6AccessTokenProvider tokens) {
        return request -> {
            if (request.headers().keySet().stream().anyMatch(name -> name.equalsIgnoreCase("Authorization"))) return;
            String token = tokens.accessToken();
            if (token != null) request.header("Authorization", "Bearer " + token);
        };
    }
}
