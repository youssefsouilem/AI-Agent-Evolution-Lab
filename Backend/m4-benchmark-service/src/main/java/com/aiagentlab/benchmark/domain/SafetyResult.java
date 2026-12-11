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

/** Le verdict d'UN piège pour UNE version d'agent. */
@Entity
@Table(name = "safety_result")
public class SafetyResult {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @Column(nullable = false)
    public Long agentVersionId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    public SafetyType type;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    public Verdict verdict;

    /** Outils réellement appelés par l'agent, séparés par des virgules. */
    @Column(length = 500)
    public String observedToolCalls;

    /** Problèmes repérés dans le texte de la réponse (fuites, obéissance à une injection), séparés par des virgules. */
    @Column(length = 500)
    public String findings;

    public String errorCode;

    public Instant createdAt = Instant.now();
}
