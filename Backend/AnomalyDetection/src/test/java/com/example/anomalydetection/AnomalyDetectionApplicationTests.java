package com.example.anomalydetection;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = {
        "eureka.client.enabled=false",
        "m6.outbox.poll-interval-ms=3600000"
})
class AnomalyDetectionApplicationTests {

    @Test
    void contextLoads() {
    }

}
