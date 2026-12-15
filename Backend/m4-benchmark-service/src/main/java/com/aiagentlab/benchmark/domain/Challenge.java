package com.aiagentlab.benchmark.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/** Un défi : une question posée à l'agent, la réponse attendue (mots-clés) et le jeu auquel il appartient. */
@Entity
@Table(name = "challenge")
public class Challenge {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "benchmark_id")
    public Benchmark benchmark;

    public String code;

    @Column(nullable = false)
    public String title;

    @Column(length = 4000)
    public String prompt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    public ScoringType scoringType = ScoringType.KEYWORD;

    /** Mots-clés séparés par des virgules (KEYWORD) ou clés JSON attendues (JSON). */
    @Column(length = 1000)
    public String expectedKeywords;

    /** OPTIMIZATION = entraînement ; VALIDATION = examen final. */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    public Split split = Split.OPTIMIZATION;

    /** Délai maximum en millisecondes : au-delà, la manche passe en ERROR (M1_TIMEOUT). */
    public long timeoutMs = 30000;
}
