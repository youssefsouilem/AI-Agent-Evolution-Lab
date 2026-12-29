package tn.esprit.evolutionlab.m5.domain;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import tn.esprit.evolutionlab.m5.domain.Enums.TrialStatus;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/** Un essai : une configuration testée (numéro 0 = configuration de départ). */
@Entity
@Table(name = "optimization_trial", uniqueConstraints = @UniqueConstraint(columnNames = {"study_id", "trial_number"}))
public class Trial {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;
    @Column(name = "study_id", nullable = false) public Long studyId;
    @Column(name = "trial_number", nullable = false) public int number;
    @JdbcTypeCode(SqlTypes.JSON) @Column(nullable = false) public Map<String, Object> params;
    @JdbcTypeCode(SqlTypes.JSON) @Column(name = "raw_scores") public List<Double> rawScores;
    public Double score;
    @Column(name = "adjusted_score") public Double adjustedScore;
    @Column(name = "safety_score") public Double safetyScore;
    @Column(name = "avg_tokens") public Double avgTokens;
    @Column(name = "avg_latency_ms") public Double avgLatencyMs;
    @Enumerated(EnumType.STRING) @Column(nullable = false) public TrialStatus status = TrialStatus.RUNNING;
    @JdbcTypeCode(SqlTypes.JSON) @Column(name = "m4_run_ids") public List<String> m4RunIds;
    @Column(name = "created_at", nullable = false) public Instant createdAt = Instant.now();
}
