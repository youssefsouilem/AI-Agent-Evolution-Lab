package com.aiagentlab.benchmark.service;

import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** Par défaut (RabbitMQ désactivé) : l'événement est seulement écrit dans les logs. */
@Component
@ConditionalOnProperty(name = "m4.rabbitmq.enabled", havingValue = "false", matchIfMissing = true)
public class LoggingEventPublisher implements EventPublisher {

    private static final Logger log = LoggerFactory.getLogger(LoggingEventPublisher.class);

    @Override
    public void publish(String eventType, Map<String, Object> payload) {
        log.info("Événement {} : {}", eventType, payload);
    }
}
