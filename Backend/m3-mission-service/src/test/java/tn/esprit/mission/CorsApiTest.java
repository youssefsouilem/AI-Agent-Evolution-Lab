package tn.esprit.mission;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties={"spring.datasource.url=jdbc:h2:mem:cors-tests;DB_CLOSE_DELAY=-1", "spring.datasource.driver-class-name=org.h2.Driver", "spring.datasource.username=sa", "spring.datasource.password=", "spring.jpa.hibernate.ddl-auto=create-drop", "m1.enabled=false", "eureka.client.enabled=false", "spring.cloud.config.enabled=false"})
@AutoConfigureMockMvc
class CorsApiTest {
    @Autowired MockMvc mvc;
    @Test void frontend5174CanPreflightAndCreateMission() throws Exception {
        mvc.perform(options("/api/missions/1/workflow").header("Origin","http://localhost:5174").header("Access-Control-Request-Method","PUT").header("Access-Control-Request-Headers","content-type"))
            .andExpect(status().isOk()).andExpect(header().string("Access-Control-Allow-Origin","http://localhost:5174"));
        mvc.perform(post("/api/missions").header("Origin","http://localhost:5174").contentType("application/json").content("{\"name\":\"CORS check\",\"objective\":\"Test\",\"selectionMode\":\"MANUAL\",\"maxAttempts\":1}"))
            .andExpect(status().isCreated()).andExpect(header().string("Access-Control-Allow-Origin","http://localhost:5174"));
    }
    @Test void unrelatedOriginIsStillRefused() throws Exception {
        mvc.perform(options("/api/missions").header("Origin","https://unrelated.invalid").header("Access-Control-Request-Method","POST"))
            .andExpect(status().isForbidden());
    }
}
