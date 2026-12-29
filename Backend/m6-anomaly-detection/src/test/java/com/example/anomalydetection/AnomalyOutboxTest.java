package com.example.anomalydetection;

import com.example.anomalydetection.api.AnomalyCheckRequest;
import com.example.anomalydetection.domain.AnomalyOutboxEvent;
import com.example.anomalydetection.repository.AnomalyOutboxRepository;
import com.example.anomalydetection.service.AnomalyCheckService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:m6-outbox-test;DB_CLOSE_DELAY=-1",
        "eureka.client.enabled=false",
        "m6.outbox.poll-interval-ms=3600000"
})
class AnomalyOutboxTest {
    @Autowired private AnomalyCheckService checks;
    @Autowired private AnomalyOutboxRepository outbox;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private PlatformTransactionManager transactionManager;

    @Test
    void detectedAnomalyIsStoredInOutboxWithM7IdsAndNoTokenMetrics() throws Exception {
        long executionId = System.nanoTime();
        checks.create(new AnomalyCheckRequest(executionId, 17L, 23L, 42_000, 900, 0,
                "SUCCESS", null));

        List<AnomalyOutboxEvent> pending = outbox.findByStatusOrderByIdAsc("PENDING",
                org.springframework.data.domain.PageRequest.of(0, 20));
        AnomalyOutboxEvent event = pending.stream()
                .filter(row -> row.getMessage().contains("\"executionId\":" + executionId))
                .findFirst().orElseThrow();
        JsonNode envelope = objectMapper.readTree(event.getMessage());
        assertEquals(1, envelope.path("version").asInt());
        assertEquals(event.getEventId(), envelope.path("eventId").asText());
        assertEquals("ANOMALY_DETECTED", envelope.path("eventType").asText());
        assertEquals("M6", envelope.path("producer").asText());
        assertEquals(17, envelope.path("payload").path("agentId").asInt());
        assertEquals(23, envelope.path("payload").path("agentVersionId").asInt());
        assertFalse(envelope.path("payload").has("tokensUsed"));
        assertFalse(envelope.path("payload").has("token"));
    }

    @Test
    void outboxRollsBackWithAnomalyTransaction() {
        long before = outbox.count();
        TransactionTemplate transaction = new TransactionTemplate(transactionManager);
        transaction.executeWithoutResult(status -> {
            checks.create(new AnomalyCheckRequest(System.nanoTime(), 19L, null, 50_000, 12, 0,
                    "SUCCESS", null));
            status.setRollbackOnly();
        });
        assertEquals(before, outbox.count());
    }
}
