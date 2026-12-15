package tn.esprit.evolutionlab.m5.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tn.esprit.evolutionlab.m5.client.*;
import tn.esprit.evolutionlab.m5.client.feign.AgentServiceClient;
import tn.esprit.evolutionlab.m5.client.feign.BenchmarkServiceClient;

/** M1 et M4 sont toujours appelés pour de vrai, avec OpenFeign. */
@Configuration
public class ClientsConfig {
    @Bean
    M1Client m1Client(AgentServiceClient feign) {
        return new FeignM1Client(feign);
    }

    @Bean
    M4Client m4Client(M5Properties p, BenchmarkServiceClient feign) {
        return new FeignM4Client(feign, p.m4TimeoutSeconds());
    }
}