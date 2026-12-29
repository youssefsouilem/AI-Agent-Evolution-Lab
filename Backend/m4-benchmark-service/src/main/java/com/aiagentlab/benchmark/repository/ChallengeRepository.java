package com.aiagentlab.benchmark.repository;

import com.aiagentlab.benchmark.domain.Challenge;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ChallengeRepository extends JpaRepository<Challenge, Long> {

    List<Challenge> findByBenchmarkIdOrderByIdAsc(Long benchmarkId);

    long countByBenchmarkId(Long benchmarkId);
}
