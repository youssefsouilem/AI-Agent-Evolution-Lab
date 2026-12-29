package tn.esprit.evolutionlab.m5.messaging;

import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.support.AmqpHeaders;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Service;
import tn.esprit.evolutionlab.m5.config.RabbitMQConfig;

import java.util.Map;

/**
 * Consommateur RabbitMQ : écoute la queue "m5.notifications" et affiche chaque événement dans la console.
 * Désactivable avec m5.notification-consumer=false.
 */
@Service
@ConditionalOnProperty(name = "m5.notification-consumer", havingValue = "true", matchIfMissing = true)
public class OptimizationEventConsumer {

    @RabbitListener(queues = RabbitMQConfig.NOTIFICATION_QUEUE)
    public void recevoirNotification(Map<String, Object> event,
                                     @Header(AmqpHeaders.RECEIVED_ROUTING_KEY) String type) {
        System.out.println("===========================");
        System.out.println(" NOUVELLE NOTIFICATION M5 ");
        System.out.println("===========================");
        System.out.println(type + " : " + event);
        System.out.println("===========================");
    }
}
