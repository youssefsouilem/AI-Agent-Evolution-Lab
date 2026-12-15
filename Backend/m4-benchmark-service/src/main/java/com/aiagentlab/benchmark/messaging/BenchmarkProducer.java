package com.aiagentlab.benchmark.messaging;

import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

/** Atelier RabbitMQ, étape E : le producteur publie un message texte dans la queue. */
@Service
@ConditionalOnProperty(name = "m4.rabbitmq.enabled", havingValue = "true")
public class BenchmarkProducer {

    private final RabbitTemplate rabbitTemplate;

    public BenchmarkProducer(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    public void envoyerNotification(String message) {
        rabbitTemplate.convertAndSend(RabbitMQConfig.BENCHMARK_QUEUE, message);
        System.out.println("Notification envoyée à RabbitMQ : " + message);
    }
}
