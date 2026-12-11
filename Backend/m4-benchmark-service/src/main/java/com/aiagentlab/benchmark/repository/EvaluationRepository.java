package com.aiagentlab.benchmark.repository;

import com.aiagentlab.benchmark.domain.Evaluation;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EvaluationRepository extends JpaRepository<Evaluation, Long> {

    List<Evaluation> findByRunIdOrderByIdAsc(Long runId);

    List<Evaluation> findByAgentVersionIdOrderByIdDesc(Long agentVersionId);

    List<Evaluation> findAllByOrderByIdDesc();

    void deleteByRunId(Long runId);
}
