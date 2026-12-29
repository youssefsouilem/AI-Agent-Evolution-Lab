package com.example.anomalydetection.service;

import com.example.anomalydetection.domain.AnomalyCheck;
import com.example.anomalydetection.domain.AnomalyOutboxEvent;
import com.example.anomalydetection.repository.AnomalyOutboxRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

@Service
public class AnomalyEventOutboxService {
    private final AnomalyOutboxRepository repository;
    private final ObjectMapper objectMapper;

    public AnomalyEventOutboxService(AnomalyOutboxRepository repository, ObjectMapper objectMapper) {
        this.repository = repository;
        this.objectMapper = objectMapper;
    }

    public void enqueue(AnomalyCheck check) {
        String eventId = UUID.randomUUID().toString();
        Instant occurredAt = Instant.now();
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("anomalyCheckId", check.getId());
        payload.put("executionId", check.getExecutionId());
        payload.put("agentId", check.getAgentId());
        payload.put("agentVersionId", check.getAgentVersionId());
        payload.put("executionStatus", check.getExecutionStatus());
        payload.put("severity", check.getSeverity().name());
        payload.put("reason", check.getReason().name());
        payload.put("anomalyScore", check.getAnomalyScore());
        payload.put("blocking", check.isBlocking());
        payload.put("detectionSource", check.getSource().name());
        payload.put("checkedAt", check.getCheckedAt().atZone(ZoneOffset.UTC).toInstant());
        Map<String, Object> envelope = new LinkedHashMap<>();
        envelope.put("version", 1);
        envelope.put("eventId", eventId);
        envelope.put("eventType", "ANOMALY_DETECTED");
        envelope.put("producer", "M6");
        envelope.put("occurredAt", occurredAt);
        envelope.put("correlationId", "execution:" + check.getExecutionId());
        envelope.put("payload", payload);
        try {
            repository.save(new AnomalyOutboxEvent(eventId, objectMapper.writeValueAsString(envelope)));
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Could not serialize M6 anomaly event " + eventId, e);
        }
    }
}
