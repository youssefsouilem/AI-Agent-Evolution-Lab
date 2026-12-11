package com.aiagentlab.benchmark.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/** Demande d'un utilisateur à l'administrateur : valider ou supprimer un benchmark. */
@Entity
@Table(name = "approval_request")
public class ApprovalRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    public RequestType type;

    @Column(nullable = false)
    public Long benchmarkId;

    public String requestedBy;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    public RequestStatus status = RequestStatus.PENDING;

    public String reason;

    public Instant createdAt = Instant.now();
    public Instant decidedAt;
}
