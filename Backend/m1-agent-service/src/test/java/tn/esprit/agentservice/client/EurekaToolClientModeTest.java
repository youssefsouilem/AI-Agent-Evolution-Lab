package tn.esprit.agentservice.client;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import static org.junit.jupiter.api.Assertions.assertInstanceOf;

@SpringBootTest(properties = {
        "EUREKA_ENABLED=true",
        "eureka.client.register-with-eureka=false",
        "eureka.client.fetch-registry=false",
        "spring.datasource.url=jdbc:h2:mem:eureka_tool_mode;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "m1.outbox.poll-interval-ms=3600000"
})
@ActiveProfiles("dev")
class EurekaToolClientModeTest {
    @Autowired private ToolClient toolClient;

    @Test
    void eurekaModeUsesLoadBalancedToolClient() {
        assertInstanceOf(EurekaToolClient.class, toolClient);
    }
}
