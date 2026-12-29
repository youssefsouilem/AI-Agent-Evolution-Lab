package com.esprit.microservice.mcpsecurity.service;

import com.esprit.microservice.mcpsecurity.config.RabbitMQConfig;
import com.esprit.microservice.mcpsecurity.util.JsonUtil;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Service;

/**
 * Producteur RabbitMQ (comme JobProducer dans l'atelier) : publie un message texte JSON
 * sur l'exchange « m2.events », consommé par M7. Si RabbitMQ est indisponible, M2 continue de fonctionner.
 */
@Service
public class EventPublisher {

    private static final Logger log = LoggerFactory.getLogger(EventPublisher.class);

    private final RabbitTemplate rabbitTemplate;

    public EventPublisher(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    public void publish(String eventType, Map<String, Object> payload) {
        Map<String, Object> event = new LinkedHashMap<>();
        event.put("eventId", UUID.randomUUID().toString());
        event.put("eventType", eventType);
        event.put("source", "M2");
        event.put("timestamp", Instant.now().toString());
        event.put("userId", currentUserId());       // M7 montre l'événement à son propriétaire
        event.put("payload", payload);

        String message = JsonUtil.toJson(event);
        try {
            rabbitTemplate.convertAndSend(RabbitMQConfig.EXCHANGE, eventType, message);
            log.info("Événement envoyé à RabbitMQ : {}", message);
        } catch (AmqpException e) {
            log.warn("RabbitMQ indisponible, événement {} non publié : {}", eventType, e.getMessage());
        }
    }

    /** Identifiant Keycloak de l'utilisateur connecté (vide s'il n'y a pas de jeton). */
    private static String currentUserId() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth instanceof JwtAuthenticationToken jwt ? jwt.getToken().getSubject() : null;
    }
}
