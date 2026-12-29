package tn.esprit.evolutionlab.m5.domain;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/** Meilleure configuration d'une étude (une ligne par étude). */
@Entity
@Table(name = "best_configuration")
public class BestConfiguration {
    @Id @Column(name = "study_id") public Long studyId;
    @Column(name = "trial_number") public int trialNumber;
    @JdbcTypeCode(SqlTypes.JSON) @Column(nullable = false) public Map<String, Object> params;
    public Double score;
    @Column(name = "baseline_score") public Double baselineScore;
    @Column(name = "validated_score") public Double validatedScore;
    @Column(name = "validated_std_dev") public Double validatedStdDev;
    /** Score des réglages de départ sur les mêmes cas de validation : c'est lui qu'on compare à validatedScore. */
    @Column(name = "baseline_validated_score") public Double baselineValidatedScore;
    public Boolean significant;
    @Column(name = "safety_score") public Double safetyScore;
    @JdbcTypeCode(SqlTypes.JSON) public List<Map<String, Object>> importance;
    @Column(name = "applied_to_m1", nullable = false) public boolean appliedToM1 = false;
    @Column(name = "applied_version_id") public Long appliedVersionId;
    @Column(nullable = false) public boolean activated = false;
    @Column(name = "applied_at") public Instant appliedAt;
}
