package com.esprit.microservice.mcpsecurity.config;

import com.esprit.microservice.mcpsecurity.repository.ServeurMcpRepository;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.HealthIndicator;
import org.springframework.stereotype.Component;

/** Atelier Actuator : apparaît sous « connecteurs » dans /actuator/health. */
@Component
public class ConnecteursHealthIndicator implements HealthIndicator {

    private final ServeurMcpRepository repository;

    public ConnecteursHealthIndicator(ServeurMcpRepository repository) {
        this.repository = repository;
    }

    @Override
    public Health health() {
        try {
            return Health.up().withDetail("serveursEnregistres", repository.count()).build();
        } catch (Exception e) {
            return Health.down().withDetail("erreur", "Base de donnees inaccessible").build();
        }
    }
}
