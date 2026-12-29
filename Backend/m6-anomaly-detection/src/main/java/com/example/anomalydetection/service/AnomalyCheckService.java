package com.example.anomalydetection.service;

import com.example.anomalydetection.api.AnomalyCheckRequest;
import com.example.anomalydetection.client.AnomalyEngineClient;
import com.example.anomalydetection.domain.Alert;
import com.example.anomalydetection.domain.AnomalyCheck;
import com.example.anomalydetection.domain.AnomalyReason;
import com.example.anomalydetection.domain.DetectionSource;
import com.example.anomalydetection.domain.ModelVersion;
import com.example.anomalydetection.domain.Severity;
import com.example.anomalydetection.repository.AnomalyCheckRepository;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;

@Service
public class AnomalyCheckService {
    private final AnomalyCheckRepository repository;
    private final ModelVersionService models;
    private final AnomalyEngineClient engine;
    private final AnomalyEventOutboxService outbox;
    public AnomalyCheckService(AnomalyCheckRepository repository, ModelVersionService models, AnomalyEngineClient engine,
                               AnomalyEventOutboxService outbox) {
        this.repository = repository;
        this.models = models;
        this.engine = engine;
        this.outbox = outbox;
    }
    public List<AnomalyCheck> findAll() { return repository.findAll(); }
    public AnomalyCheck findById(Long id) { return repository.findById(id).orElseThrow(() -> new IllegalArgumentException("Anomaly check not found: " + id)); }
    @Transactional
    public AnomalyCheck create(AnomalyCheckRequest r) {
        validate(r);
        ModelVersion model = r.modelVersionId() == null ? models.active().stream().findFirst().orElse(null) : models.findById(r.modelVersionId());
        Assessment assessment = assess(r, model);
        AnomalyCheck check = new AnomalyCheck(r.executionId(), r.agentId(), r.agentVersionId(), r.durationMs(), r.tokensUsed(),
                r.retryCount(), r.executionStatus(), assessment.score(), assessment.detected(), assessment.severity(),
                assessment.reason(), assessment.blocking(), assessment.source(), model);
        if (assessment.detected()) check.setAlert(new Alert(assessment.severity(), assessment.reason().name().replace('_', ' '), check));
        AnomalyCheck saved = repository.saveAndFlush(check);
        if (assessment.detected()) outbox.enqueue(saved);
        return saved;
    }
    @Transactional
    public AnomalyCheck update(Long id, AnomalyCheckRequest r) {
        AnomalyCheck check = findById(id); validate(r);
        check.update(r.agentId(), r.agentVersionId(), r.durationMs(), r.tokensUsed(), r.retryCount(), r.executionStatus());
        return check;
    }
    @Transactional
    public void delete(Long id) { repository.delete(findById(id)); }
    public List<AnomalyCheck> byAgent(Long id) { return repository.findByAgentIdOrderByCheckedAtDesc(id); }
    public List<AnomalyCheck> byExecution(Long id) { return repository.findByExecutionIdOrderByCheckedAtDesc(id); }
    public List<AnomalyCheck> detected() { return repository.findByAnomalyDetectedTrueOrderByCheckedAtDesc(); }
    public List<AnomalyCheck> between(LocalDateTime from, LocalDateTime to) { return repository.findByCheckedAtBetweenOrderByCheckedAtDesc(from, to); }
    public Map<String, Long> summary() { return Map.of("totalChecks", repository.count(), "detectedAnomalies", repository.countByAnomalyDetectedTrue(), "minor", repository.countBySeverity(Severity.MINOR), "critical", repository.countBySeverity(Severity.CRITICAL)); }
    private void validate(AnomalyCheckRequest r) {
        if (r.executionId() == null || r.agentId() == null || r.executionStatus() == null || r.executionStatus().isBlank()) throw new IllegalArgumentException("Execution id, agent id and execution status are required");
        if (r.durationMs() < 0 || r.tokensUsed() < 0 || r.retryCount() < 0) throw new IllegalArgumentException("Metrics cannot be negative");
    }
    private Assessment assess(AnomalyCheckRequest r, ModelVersion model) {
        if (!"SUCCESS".equalsIgnoreCase(r.executionStatus())) return new Assessment(1.0, true, Severity.CRITICAL, AnomalyReason.EXECUTION_FAILURE, true, DetectionSource.RULE);
        if (r.retryCount() >= 3) return new Assessment(.85, true, Severity.CRITICAL, AnomalyReason.EXCESSIVE_RETRIES, true, DetectionSource.RULE);
        if (r.durationMs() > 30_000) return new Assessment(.75, true, Severity.MINOR, AnomalyReason.HIGH_LATENCY, false, DetectionSource.RULE);
        if (r.tokensUsed() > 100_000) return new Assessment(.70, true, Severity.MINOR, AnomalyReason.HIGH_TOKEN_USAGE, false, DetectionSource.RULE);
        // Deterministic rules found nothing: ask the Python Isolation Forest engine (POST /score).
        // If the engine is down or disabled we never invent a score: rules-only result, source RULE.
        return engine.score(r.durationMs(), r.tokensUsed(), r.retryCount())
                .map(s -> s.outlier()
                        ? new Assessment(s.anomalyScore(), true, Severity.MINOR, AnomalyReason.STATISTICAL_OUTLIER, false, DetectionSource.ISOLATION_FOREST)
                        : new Assessment(s.anomalyScore(), false, Severity.NONE, AnomalyReason.NONE, false, DetectionSource.ISOLATION_FOREST))
                .orElseGet(() -> new Assessment(0.0, false, Severity.NONE, AnomalyReason.NONE, false, DetectionSource.RULE));
    }
    private record Assessment(double score, boolean detected, Severity severity, AnomalyReason reason, boolean blocking, DetectionSource source) {}
}
