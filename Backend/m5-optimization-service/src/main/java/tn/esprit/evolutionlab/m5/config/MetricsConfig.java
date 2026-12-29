package tn.esprit.evolutionlab.m5.config;

import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.binder.MeterBinder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tn.esprit.evolutionlab.m5.domain.Enums.StudyStatus;
import tn.esprit.evolutionlab.m5.repo.OutboxRepository;
import tn.esprit.evolutionlab.m5.repo.StudyRepository;

/**
 * Mesures propres à M5, en plus de celles de Spring (requêtes, mémoire, base).
 * Prometheus les lit sur /actuator/prometheus, et Grafana les affiche.
 */
@Configuration
public class MetricsConfig {

    @Bean
    MeterBinder m5Metrics(StudyRepository studies, OutboxRepository outbox) {
        return registry -> {
            // Une mesure par statut : m5_studies{status="RUNNING"}, m5_studies{status="COMPLETED"}...
            for (StudyStatus status : StudyStatus.values()) {
                Gauge.builder("m5.studies", studies, repo -> repo.countByStatus(status))
                        .tag("status", status.name())
                        .description("Nombre d'études par statut")
                        .register(registry);
            }
            // Reste à 0 quand RabbitMQ marche ; monte quand il est en panne
            Gauge.builder("m5.events.waiting", outbox, repo -> repo.countByStatus("PENDING"))
                    .description("Événements qui attendent RabbitMQ")
                    .register(registry);
        };
    }
}
