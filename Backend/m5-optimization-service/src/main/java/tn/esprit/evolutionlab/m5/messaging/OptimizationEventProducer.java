package tn.esprit.evolutionlab.m5.messaging;

import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import tn.esprit.evolutionlab.m5.config.RabbitMQConfig;

import java.util.Map;

/**
 * Producteur RabbitMQ de M5. Publie un événement sur l'exchange "m5.events".
 * Événements : OPTIMIZATION_CREATED, OPTIMIZATION_COMPLETED, OPTIMIZATION_FAILED,
 * OPTIMIZATION_CANCELLED, OPTIMIZATION_APPLIED.
 */
@Service
public class OptimizationEventProducer {
    private final ObjectProvider<RabbitTemplate> rabbitTemplate;   // absent en profil "local" (sans RabbitMQ)

    public OptimizationEventProducer(ObjectProvider<RabbitTemplate> rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    public boolean available() { return rabbitTemplate.getIfAvailable() != null; }

    /**
     * Envoie l'événement (message persistant). Lève une exception si RabbitMQ ne répond pas.
     * messageId : identifiant unique de l'événement. M7 s'en sert pour ne jamais l'enregistrer deux fois.
     */
    public void envoyerEvenement(String messageId, String type, Map<String, Object> payload) {
        RabbitTemplate template = rabbitTemplate.getIfAvailable();
        if (template == null) throw new IllegalStateException("RabbitMQ n'est pas configuré");
        template.convertAndSend(RabbitMQConfig.EXCHANGE, type, payload, m -> {
            m.getMessageProperties().setDeliveryMode(MessageDeliveryMode.PERSISTENT);
            m.getMessageProperties().setMessageId(messageId);
            return m;
        });
        System.out.println("Notification envoyée à RabbitMQ : " + type + " " + payload);
    }
}
