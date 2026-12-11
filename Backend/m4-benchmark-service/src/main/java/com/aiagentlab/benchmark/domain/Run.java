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

/** Une manche : le passage d'un benchmark par UNE version d'agent. Une relance crée toujours une nouvelle manche. */
@Entity
@Table(name = "run")
public class Run {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @Column(nullable = false)
    public Long benchmarkId;

    @Column(nullable = false)
    public Long agentVersionId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    public RunStatus status = RunStatus.PENDING;

    public int progress;
    public int total;

    /** Cause d'une ERROR : M1_UNAVAILABLE, M1_TIMEOUT, INTERNAL_ERROR. */
    public String errorCode;

    public Integer score;
    public Double successRate;
    public Double speedScore;
    public Double economyScore;
    public Double avgLatencyMs;
    public Double avgTokens;

    public Long retryOfRunId;
    public Long retriedByRunId;

    public String createdBy;
    public Instant createdAt = Instant.now();
    public Instant finishedAt;
}
