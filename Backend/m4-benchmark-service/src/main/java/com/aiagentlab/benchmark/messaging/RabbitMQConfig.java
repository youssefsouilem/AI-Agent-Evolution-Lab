package com.aiagentlab.benchmark.messaging;

import org.springframework.amqp.core.Queue;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Atelier RabbitMQ, étape C : déclarer la queue (durable). Active seulement avec RABBITMQ_ENABLED=true.
 * M7 (journal des événements) n'aura qu'à écouter cette même queue.
 */
@Configuration
@ConditionalOnProperty(name = "m4.rabbitmq.enabled", havingValue = "true")
public class RabbitMQConfig {

    public static final String BENCHMARK_QUEUE = "benchmarkQueue";

    @Bean
    public Queue benchmarkQueue() {
        return new Queue(BENCHMARK_QUEUE, true);
    }
}
