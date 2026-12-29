package tn.esprit.evolutionlab.m5.domain;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.Map;

/** Événement à envoyer à M7 via RabbitMQ (table "outbox" : rejouable si RabbitMQ est en panne). */
@Entity
@Table(name = "event_outbox")
public class OutboxEvent {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;
    @Column(name = "event_type", nullable = false) public String eventType;
    @JdbcTypeCode(SqlTypes.JSON) @Column(nullable = false) public Map<String, Object> payload;
    @Column(nullable = false) public String status = "PENDING";   // PENDING | SENT
    @Column(nullable = false) public int attempts = 0;
    @Column(name = "created_at", nullable = false) public Instant createdAt = Instant.now();
    @Column(name = "sent_at") public Instant sentAt;
}
