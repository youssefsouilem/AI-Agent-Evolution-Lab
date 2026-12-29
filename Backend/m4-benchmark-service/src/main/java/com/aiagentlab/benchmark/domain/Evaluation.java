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

/** Le résultat d'UN défi dans UNE manche. ERROR = échec technique, jamais compté comme réussi. */
@Entity
@Table(name = "evaluation")
public class Evaluation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @Column(nullable = false)
    public Long runId;

    @Column(nullable = false)
    public Long challengeId;

    @Column(nullable = false)
    public Long agentVersionId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    public EvaluationStatus status;

    /** 100 si le défi est réussi, 0 sinon. */
    public int successScore;
    public long latencyMs;
    public int costEstimate;

    public String errorCode;
    @Column(length = 500)
    public String errorMessage;

    public Instant createdAt = Instant.now();
}
