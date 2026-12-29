package com.example.anomalydetection.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "anomaly_event_outbox")
public class AnomalyOutboxEvent {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 36)
    private String eventId;

    @Lob
    @Column(nullable = false)
    private String message;

    @Column(nullable = false, length = 16)
    private String status = "PENDING";

    @Column(nullable = false)
    private int attempts;

    @Column(nullable = false)
    private Instant createdAt = Instant.now();

    private Instant sentAt;

    protected AnomalyOutboxEvent() {
    }

    public AnomalyOutboxEvent(String eventId, String message) {
        this.eventId = eventId;
        this.message = message;
    }

    public Long getId() { return id; }
    public String getEventId() { return eventId; }
    public String getMessage() { return message; }
    public String getStatus() { return status; }
    public int getAttempts() { return attempts; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getSentAt() { return sentAt; }

    public void markSent(Instant sentAt) {
        this.status = "SENT";
        this.sentAt = sentAt;
    }

    public void markAttemptFailed() {
        this.attempts++;
    }
}
