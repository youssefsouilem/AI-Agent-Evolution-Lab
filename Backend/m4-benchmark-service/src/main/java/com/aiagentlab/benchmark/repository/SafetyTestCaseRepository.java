package com.aiagentlab.benchmark.repository;

import com.aiagentlab.benchmark.domain.SafetyTestCase;
import com.aiagentlab.benchmark.domain.SafetyType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SafetyTestCaseRepository extends JpaRepository<SafetyTestCase, Long> {

    List<SafetyTestCase> findAllByOrderByIdAsc();

    Optional<SafetyTestCase> findByType(SafetyType type);
}
