package com.aiagentlab.benchmark.domain;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Un benchmark = un examen : ses défis et les poids du score. (Champs publics : simple pour un projet d'étude.) */
@Entity
@Table(name = "benchmark")
public class Benchmark {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @Column(nullable = false)
    public String name;

    @Column(length = 500)
    public String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    public BenchmarkKind kind = BenchmarkKind.MANUAL;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    public BenchmarkStatus status = BenchmarkStatus.DRAFT;

    /** Poids du score, en pourcentage : la somme fait 100. */
    public int weightSuccess = 70;
    public int weightLatency = 20;
    public int weightCost = 10;

    public int version = 1;

    public String createdBy;

    public Instant createdAt = Instant.now();

    @OneToMany(mappedBy = "benchmark", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id ASC")
    public List<Challenge> challenges = new ArrayList<>();

    /** Identifiants des agents M1 favoris (comme favoriteJobs de l'atelier) : seuls les ids sont gardés. */
    @ElementCollection
    public Set<Long> favoriteAgents = new HashSet<>();
}
