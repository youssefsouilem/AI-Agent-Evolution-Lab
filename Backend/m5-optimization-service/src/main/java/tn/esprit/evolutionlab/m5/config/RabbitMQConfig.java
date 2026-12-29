package tn.esprit.evolutionlab.m5.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Communication asynchrone de M5 avec RabbitMQ.
 * - Exchange "m5.events" (type topic) : M5 y publie ses événements, la clé de routage = type d'événement.
 * - Queue "m5.notifications" : reçoit tous les événements (clé "#") ; M5 les affiche dans sa console.
 * M7 (journal) crée sa propre queue et la relie au même exchange.
 */
@Configuration
public class RabbitMQConfig {
    public static final String EXCHANGE = "m5.events";
    public static final String NOTIFICATION_QUEUE = "m5.notifications";

    @Bean
    public TopicExchange m5Exchange() {
        return new TopicExchange(EXCHANGE, true, false);       // durable
    }

    @Bean
    public Queue notificationQueue() {
        return new Queue(NOTIFICATION_QUEUE, true);            // durable
    }

    @Bean
    public Binding notificationBinding(Queue notificationQueue, TopicExchange m5Exchange) {
        return BindingBuilder.bind(notificationQueue).to(m5Exchange).with("#");
    }

    /** Les messages voyagent en JSON. */
    @Bean
    public MessageConverter jsonMessageConverter() {
        return new Jackson2JsonMessageConverter();
    }
}
