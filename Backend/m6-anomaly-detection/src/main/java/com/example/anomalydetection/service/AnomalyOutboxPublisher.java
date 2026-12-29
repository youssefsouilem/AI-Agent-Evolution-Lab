package com.example.anomalydetection.service;

import com.example.anomalydetection.config.RabbitMQConfig;
import com.example.anomalydetection.domain.AnomalyOutboxEvent;
import com.example.anomalydetection.repository.AnomalyOutboxRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.TimeUnit;

@Service
public class AnomalyOutboxPublisher {
    private static final Logger log = LoggerFactory.getLogger(AnomalyOutboxPublisher.class);
    private final AnomalyOutboxRepository repository;
    private final RabbitTemplate rabbitTemplate;
    private final long confirmTimeoutMs;

    public AnomalyOutboxPublisher(AnomalyOutboxRepository repository, RabbitTemplate rabbitTemplate,
                                  @org.springframework.beans.factory.annotation.Value(
                                          "${m6.outbox.confirm-timeout-ms:5000}") long confirmTimeoutMs) {
        this.repository = repository;
        this.rabbitTemplate = rabbitTemplate;
        this.confirmTimeoutMs = confirmTimeoutMs;
    }

    @Scheduled(fixedDelayString = "${m6.outbox.poll-interval-ms:5000}")
    @Transactional
    public void publishPending() {
        List<AnomalyOutboxEvent> pending =
                repository.findByStatusOrderByIdAsc("PENDING", PageRequest.of(0, 50));
        for (AnomalyOutboxEvent event : pending) {
            try {
                publish(event);
                event.markSent(Instant.now());
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                event.markAttemptFailed();
                log.warn("Interrupted while publishing anomaly event {}; it remains pending.", event.getEventId(), e);
                return;
            } catch (Exception e) {
                event.markAttemptFailed();
                log.warn("Could not publish anomaly event {}; it remains pending for retry.",
                        event.getEventId(), e);
                return;
            }
        }
    }

    private void publish(AnomalyOutboxEvent event) throws Exception {
        MessageProperties properties = new MessageProperties();
        properties.setContentType(MessageProperties.CONTENT_TYPE_JSON);
        properties.setDeliveryMode(MessageDeliveryMode.PERSISTENT);
        properties.setMessageId(event.getEventId());
        Message message = new Message(event.getMessage().getBytes(StandardCharsets.UTF_8), properties);
        CorrelationData correlation = new CorrelationData(event.getEventId());
        rabbitTemplate.send(RabbitMQConfig.EXCHANGE, RabbitMQConfig.ROUTING_KEY, message, correlation);
        CorrelationData.Confirm confirm = correlation.getFuture().get(confirmTimeoutMs, TimeUnit.MILLISECONDS);
        if (!confirm.ack()) {
            throw new IllegalStateException("RabbitMQ rejected the publish: " + confirm.reason());
        }
    }
}
