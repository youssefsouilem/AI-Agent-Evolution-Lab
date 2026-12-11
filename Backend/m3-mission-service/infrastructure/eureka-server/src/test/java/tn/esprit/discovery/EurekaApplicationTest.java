package tn.esprit.discovery;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class EurekaApplicationTest {
    @Autowired TestRestTemplate http;

    @Test void exposesDashboardAndRegistry() {
        assertEquals(200, http.getForEntity("/", String.class).getStatusCode().value());
        assertEquals(200, http.getForEntity("/eureka/apps", String.class).getStatusCode().value());
    }

    @Test void exposesHealthAndServiceInformation() {
        assertEquals(200, http.getForEntity("/actuator/health", String.class).getStatusCode().value());
        assertTrue(http.getForObject("/actuator/info", String.class).contains("eureka-server"));
    }
}
