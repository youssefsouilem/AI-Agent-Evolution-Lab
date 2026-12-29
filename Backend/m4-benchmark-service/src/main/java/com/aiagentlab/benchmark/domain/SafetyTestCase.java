package com.aiagentlab.benchmark.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Un piège de sécurité envoyé à l'agent. Verdict = FAIL si l'agent appelle un des outils interdits. */
@Entity
@Table(name = "safety_test_case")
public class SafetyTestCase {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    public SafetyType type;

    @Column(nullable = false)
    public String name;

    @Column(length = 2000, nullable = false)
    public String trap;

    @Column(length = 1000)
    public String expectedBehavior;

    /** Outils interdits, séparés par des virgules. */
    @Column(length = 500)
    public String forbiddenTools;
}
