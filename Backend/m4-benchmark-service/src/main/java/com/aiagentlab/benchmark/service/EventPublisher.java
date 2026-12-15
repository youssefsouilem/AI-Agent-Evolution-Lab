package com.aiagentlab.benchmark.service;

import java.util.Map;

/**
 * Événements de M4 vers M7 (journalisation) : BATTLE_EVALUATED et SAFETY_TEST_COMPLETED.
 * Aujourd'hui ils sont seulement écrits dans les logs ; plus tard une classe RabbitMQ prendra le relais.
 */
public interface EventPublisher {

    void publish(String eventType, Map<String, Object> payload);
}
