package com.aiagentlab.benchmark.repository;

import com.aiagentlab.benchmark.domain.Run;
import com.aiagentlab.benchmark.domain.RunStatus;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RunRepository extends JpaRepository<Run, Long> {

    List<Run> findAllByOrderByIdDesc();

    List<Run> findByBenchmarkIdOrderByIdDesc(Long benchmarkId);

    List<Run> findByBenchmarkIdAndStatusOrderByIdDesc(Long benchmarkId, RunStatus status);

    boolean existsByAgentVersionIdAndStatusIn(Long agentVersionId, Collection<RunStatus> statuses);

    void deleteByBenchmarkId(Long benchmarkId);
}
