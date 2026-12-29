package com.example.anomalydetection.repository;

import com.example.anomalydetection.domain.AnomalyOutboxEvent;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AnomalyOutboxRepository extends JpaRepository<AnomalyOutboxEvent, Long> {
    List<AnomalyOutboxEvent> findByStatusOrderByIdAsc(String status, Pageable pageable);
}
