package com.example.eventlogging;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest(properties = {
    "spring.rabbitmq.listener.simple.auto-startup=false",
    "spring.rabbitmq.dynamic=false"
})
@ActiveProfiles("rabbitmq")
class EventLoggingApplicationTests {

    @Test
    void contextLoads() {
    }

}
