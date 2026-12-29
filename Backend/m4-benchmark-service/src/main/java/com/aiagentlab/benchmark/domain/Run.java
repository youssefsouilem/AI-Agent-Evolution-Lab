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
    /** Identifiant Keycloak (sub) du propriétaire : envoyé à M7 pour ranger l'événement dans son historique. */
    public String ownerId;
    public Instant createdAt = Instant.now();

    // ---- Manche lancée par M5 (vides pour une manche lancée depuis M4)
    /** Agent de M1 (M1 exécute par agent : POST /api/agents/{agentId}/execute). */
    public Long agentId;
    /** Réglages de l'essai à appliquer à l'agent, en JSON (ex. {"temperature":0.4}). */
    @Column(columnDefinition = "TEXT")
    public String paramsJson;
    /** OPTIMIZATION (3 défis sur 4) ou VALIDATION (le 4e défi) ; vide = tous les défis. */
    public String split;
    public Long studyId;
    public Integer trialNumber;
    public Instant finishedAt;
}
