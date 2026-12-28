package com.example.eventlogging.consumer;

import java.nio.charset.StandardCharsets;

import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.Exchange;
import org.springframework.amqp.rabbit.annotation.Queue;
import org.springframework.amqp.rabbit.annotation.QueueBinding;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Service;

/**
 * Reçoit les événements de M2 (outils MCP).
 * La queue "m7.tools" est reliée à l'exchange "m2.events" avec la clé "#" (tous les événements).
 */
@Service
public class ToolEventConsumer {
    @RabbitListener(bindings = @QueueBinding(
            value = @Queue(name = "m7.tools", durable = "true"),
            exchange = @Exchange(name = "m2.events", type = "topic"),
            key = "#"))
    public void recevoirEvenement(Message message) {
        System.out.println("===========================");
        System.out.println("   NOUVEL EVENEMENT DE M2   ");
        System.out.println("===========================");
        System.out.println(message.getMessageProperties().getReceivedRoutingKey());
        System.out.println(new String(message.getBody(), StandardCharsets.UTF_8));
        System.out.println("===========================");
    }
}
