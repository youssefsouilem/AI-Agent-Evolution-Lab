package com.aiagentlab.benchmark.repository;

import com.aiagentlab.benchmark.domain.SafetyResult;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SafetyResultRepository extends JpaRepository<SafetyResult, Long> {

    List<SafetyResult> findByAgentVersionIdOrderByIdDesc(Long agentVersionId);
}
