package com.aiagentlab.benchmark.repository;

import com.aiagentlab.benchmark.domain.Benchmark;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BenchmarkRepository extends JpaRepository<Benchmark, Long> {

    List<Benchmark> findAllByOrderByIdAsc();
}
