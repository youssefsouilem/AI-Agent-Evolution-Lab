package tn.esprit.evolutionlab.m5.domain;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import tn.esprit.evolutionlab.m5.domain.Enums.StudyStatus;

import java.time.Instant;
import java.util.Map;

/** Une étude d'optimisation. Les champs sont publics volontairement (accès direct par JPA, code plus court). */
@Entity
@Table(name = "optimization_study")
public class Study {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;
    @Column(nullable = false) public String name;
    @Column(name = "owner_id", nullable = false) public String ownerId;
    @Column(name = "owner_name") public String ownerName;
    @Column(name = "agent_id", nullable = false) public Long agentId;
    @Column(name = "agent_name") public String agentName;
    @Column(name = "base_version_id", nullable = false) public Long baseVersionId;
    @Column(name = "benchmark_id", nullable = false) public Long benchmarkId;
    @Column(name = "benchmark_name") public String benchmarkName;
    @Column(name = "benchmark_version") public String benchmarkVersion;
    @Enumerated(EnumType.STRING) @Column(nullable = false) public StudyStatus status = StudyStatus.PENDING;
    @Column(nullable = false) public String phase = "SEARCH";
    @Column(name = "max_trials", nullable = false) public int maxTrials;
    @Column(nullable = false) public String objective;
    @Column(name = "repeats_per_trial", nullable = false) public int repeatsPerTrial;
    @Column(name = "early_stop_mode", nullable = false) public String earlyStopMode;
    @Column(name = "early_stop_patience") public Integer earlyStopPatience;
    @Column(name = "max_duration_minutes", nullable = false) public int maxDurationMinutes;
    @Column(name = "max_total_tokens") public Long maxTotalTokens;
    @Column(name = "min_safety_score", nullable = false) public int minSafetyScore;
    @Column(nullable = false) public String sampler;
    @Column(name = "seed_value") public Long seed;
    @Column(name = "optuna_version") public String optunaVersion;
    @JdbcTypeCode(SqlTypes.JSON) @Column(name = "search_space", nullable = false) public Map<String, Object> searchSpace;
    @JdbcTypeCode(SqlTypes.JSON) @Column(name = "fixed_params", nullable = false) public Map<String, Object> fixedParams;
    @JdbcTypeCode(SqlTypes.JSON) @Column(name = "base_params", nullable = false) public Map<String, Object> baseParams;
    @Column(name = "stop_reason") public String stopReason;
    @Column(name = "failure_reason") public String failureReason;
    @Column(name = "last_apply_error") public String lastApplyError;
    @Column(name = "mlflow_experiment_id") public String mlflowExperimentId;
    @Column(name = "total_tokens", nullable = false) public long totalTokens = 0;
    @Column(name = "convergence_json", columnDefinition = "text") public String convergenceJson;
    @Column(name = "created_at", nullable = false) public Instant createdAt = Instant.now();
    @Column(name = "started_at") public Instant startedAt;
    @Column(name = "finished_at") public Instant finishedAt;
}
