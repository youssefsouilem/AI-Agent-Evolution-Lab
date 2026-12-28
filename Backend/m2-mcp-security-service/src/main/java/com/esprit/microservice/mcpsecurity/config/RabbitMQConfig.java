package com.esprit.microservice.mcpsecurity.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Communication asynchrone M2 -> M7 avec RabbitMQ (même principe que M5).
 * - Exchange "m2.events" (type topic) : la clé de routage est le type d'événement.
 * - Queue "m7.tools" : lue par M7. Elle est aussi déclarée ici, avec les mêmes paramètres, pour qu'un message
 *   publié avant le démarrage de M7 ne soit pas perdu.
 */
@Configuration
public class RabbitMQConfig {
    public static final String EXCHANGE = "m2.events";
    public static final String M7_QUEUE = "m7.tools";

    @Bean
    public TopicExchange m2Exchange() {
        return new TopicExchange(EXCHANGE, true, false);
    }

    @Bean
    public Queue m7ToolsQueue() {
        return new Queue(M7_QUEUE, true);
    }

    @Bean
    public Binding m7ToolsBinding(Queue m7ToolsQueue, TopicExchange m2Exchange) {
        return BindingBuilder.bind(m7ToolsQueue).to(m2Exchange).with("#");
    }
}
