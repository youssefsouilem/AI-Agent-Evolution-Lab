package tn.esprit.mission.producer;

import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Service;

@Service
public class
MissionProducer {
    private final RabbitTemplate rabbitTemplate;

    public MissionProducer(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    public void envoyerNotification(String message) {
        rabbitTemplate.convertAndSend("missionQueue", message);
        System.out.println("Notification envoyée à RabbitMQ : " + message);
    }
}
