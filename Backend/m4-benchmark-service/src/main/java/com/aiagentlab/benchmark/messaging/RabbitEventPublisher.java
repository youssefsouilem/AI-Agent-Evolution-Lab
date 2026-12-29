package com.aiagentlab.benchmark.messaging;

import com.aiagentlab.benchmark.service.EventPublisher;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.LinkedHashMap;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Atelier RabbitMQ, étape F : les événements de M4 (BATTLE_EVALUATED, SAFETY_TEST_COMPLETED) partent vers RabbitMQ.
 * Message = texte JSON : {"type":"BATTLE_EVALUATED","payload":{...}}. Si RabbitMQ est arrêté, on écrit un
 * avertissement et M4 continue (une manche ne doit jamais échouer à cause de la messagerie).
 */
@Component
@ConditionalOnProperty(name = "m4.rabbitmq.enabled", havingValue = "true")
public class RabbitEventPublisher implements EventPublisher {

    private static final Logger log = LoggerFactory.getLogger(RabbitEventPublisher.class);

    private final BenchmarkProducer producer;
    private final ObjectMapper mapper = new ObjectMapper();

    public RabbitEventPublisher(BenchmarkProducer producer) {
        this.producer = producer;
    }

    @Override
    public void publish(String eventType, Map<String, Object> payload) {
        try {
            Map<String, Object> message = new LinkedHashMap<>();
            message.put("type", eventType);
            // Identité du message pour M7 : eventId unique (pas de doublon), date, et propriétaire (sub Keycloak).
            message.put("eventId", java.util.UUID.randomUUID().toString());
            message.put("occurredAt", java.time.Instant.now().toString());
            Object owner = payload.get("ownerId");
            if (owner != null) {
                message.put("ownerId", owner.toString());
            }
            message.put("payload", payload);
            producer.envoyerNotification(mapper.writeValueAsString(message));
        } catch (Exception e) {
            log.warn("Événement {} non envoyé à RabbitMQ : {}", eventType, e.getMessage());
        }
    }
}
