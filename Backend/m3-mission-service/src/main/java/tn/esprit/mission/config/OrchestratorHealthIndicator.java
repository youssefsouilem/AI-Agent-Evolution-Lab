package tn.esprit.mission.config;

import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.HealthIndicator;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component("orchestrator")
@ConditionalOnProperty(name = "orchestrator.enabled", havingValue = "true")
public class OrchestratorHealthIndicator implements HealthIndicator {
    private final RestClient client;

    public OrchestratorHealthIndicator(RestClient.Builder builder,
            @Value("${orchestrator.base-url:http://127.0.0.1:8093}") String url) {
        var factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(1500);
        factory.setReadTimeout(1500);
        client = builder.clone().baseUrl(url).requestFactory(factory).build();
    }

    @Override
    public Health health() {
        try {
            var response = client.get().uri("/health").retrieve().body(Map.class);
            if (response != null && "UP".equals(response.get("status"))) {
                return Health.up().build();
            }
            return Health.down().withDetail("reason", "Invalid engine health response").build();
        } catch (Exception error) {
            return Health.down().withDetail("reason", "Python engine unavailable").build();
        }
    }
}
