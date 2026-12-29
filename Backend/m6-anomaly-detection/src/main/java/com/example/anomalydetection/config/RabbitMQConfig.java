package com.example.anomalydetection.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.Map;

@Configuration
public class RabbitMQConfig {
    public static final String EXCHANGE = "m6.events";
    public static final String ROUTING_KEY = "anomaly.detected";
    public static final String QUEUE = "m7.anomalies";
    public static final String DEAD_LETTER_EXCHANGE = "m6.events.dlx";
    public static final String DEAD_LETTER_QUEUE = "m7.anomalies.dlq";
    public static final String DEAD_LETTER_ROUTING_KEY = "m7.anomalies.dlq";

    @Bean
    TopicExchange m6EventsExchange() {
        return new TopicExchange(EXCHANGE, true, false);
    }

    @Bean
    TopicExchange m6DeadLetterExchange() {
        return new TopicExchange(DEAD_LETTER_EXCHANGE, true, false);
    }

    @Bean
    Queue m7AnomaliesQueue() {
        return new Queue(QUEUE, true, false, false, Map.of(
                "x-dead-letter-exchange", DEAD_LETTER_EXCHANGE,
                "x-dead-letter-routing-key", DEAD_LETTER_ROUTING_KEY));
    }

    @Bean
    Queue m7AnomaliesDeadLetterQueue() {
        return new Queue(DEAD_LETTER_QUEUE, true);
    }

    @Bean
    Binding m7AnomaliesBinding(Queue m7AnomaliesQueue, TopicExchange m6EventsExchange) {
        return BindingBuilder.bind(m7AnomaliesQueue).to(m6EventsExchange).with(ROUTING_KEY);
    }

    @Bean
    Binding m7AnomaliesDeadLetterBinding(Queue m7AnomaliesDeadLetterQueue,
                                         TopicExchange m6DeadLetterExchange) {
        return BindingBuilder.bind(m7AnomaliesDeadLetterQueue)
                .to(m6DeadLetterExchange).with(DEAD_LETTER_ROUTING_KEY);
    }
}
