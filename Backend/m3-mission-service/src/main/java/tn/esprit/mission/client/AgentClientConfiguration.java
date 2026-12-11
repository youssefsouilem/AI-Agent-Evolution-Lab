package tn.esprit.mission.client;

import feign.RequestInterceptor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;

// Scoped to AgentClient: not component-scanned as a global configuration.
public class AgentClientConfiguration {
    @Bean
    public RequestInterceptor authorization(@Value("${m1.bearer-token:}") String token) {
        return request -> {
            if (token != null && !token.isBlank()) {
                request.header("Authorization", "Bearer " + token);
            }
        };
    }
}
