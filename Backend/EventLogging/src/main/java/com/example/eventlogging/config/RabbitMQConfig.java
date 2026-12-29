package com.example.eventlogging.config;

import org.springframework.amqp.core.Queue;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMQConfig {
    public static final String MISSION_QUEUE = "missionQueue";

    @Bean
    public Queue missionQueue() {
        return new Queue(MISSION_QUEUE, true);
    }
}
