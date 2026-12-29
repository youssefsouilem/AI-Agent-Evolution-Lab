package tn.esprit.evolutionlab.m5.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import tn.esprit.evolutionlab.m5.config.M5Properties;
import tn.esprit.evolutionlab.m5.config.RabbitMQConfig;
import tn.esprit.evolutionlab.m5.domain.OutboxEvent;
import tn.esprit.evolutionlab.m5.messaging.OptimizationEventProducer;
import tn.esprit.evolutionlab.m5.repo.OutboxRepository;
import tn.esprit.evolutionlab.m5.web.dto.EventResponse;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * Journalisation vers M7 : l'événement est d'abord écrit en base (table outbox), puis envoyé à RabbitMQ.
 * Si RabbitMQ est en panne, l'événement reste PENDING et sera rejoué. L'optimisation n'est jamais bloquée.
 */
@Service
public class OutboxService {
    public static final String EXCHANGE = RabbitMQConfig.EXCHANGE;
    private static final Logger log = LoggerFactory.getLogger(OutboxService.class);

    private final OutboxRepository repo;
    private final OptimizationEventProducer producer;
    private final M5Properties props;

    public OutboxService(OutboxRepository repo, OptimizationEventProducer producer, M5Properties props) {
        this.repo = repo;
        this.producer = producer;
        this.props = props;
    }

    public void add(String type, Map<String, Object> payload) {
        OutboxEvent e = new OutboxEvent();
        e.eventType = type;
        e.payload = payload;
        repo.save(e);
    }

    @Scheduled(fixedDelay = 5000)
    public void publishPending() {
        if (!props.outboxEnabled() || !producer.available()) return;
        List<OutboxEvent> batch = repo.findByStatusOrderByIdAsc("PENDING", PageRequest.of(0, 50));
        for (OutboxEvent e : batch) {
            try {
                producer.envoyerEvenement("m5-" + e.id + "-" + e.createdAt.toEpochMilli(), e.eventType, e.payload);
                e.status = "SENT";
                e.sentAt = Instant.now();
            } catch (Exception ex) {
                e.attempts++;
                log.warn("Événement {} non envoyé (essai {}): {}", e.id, e.attempts, ex.getMessage());
                repo.save(e);
                return; // RabbitMQ semble en panne : on réessaiera au prochain passage
            }
            repo.save(e);
        }
    }

    /** Derniers événements, du plus récent au plus ancien (administrateur). */
    public List<EventResponse> latest(int size) {
        return repo.findAllByOrderByIdDesc(PageRequest.of(0, Math.min(Math.max(size, 1), 200))).stream().map(EventResponse::of).toList();
    }

    public long pending() { return repo.countByStatus("PENDING"); }
}
