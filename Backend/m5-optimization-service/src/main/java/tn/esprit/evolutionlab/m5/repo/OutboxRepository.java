package tn.esprit.evolutionlab.m5.repo;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import tn.esprit.evolutionlab.m5.domain.OutboxEvent;

import java.util.List;

public interface OutboxRepository extends JpaRepository<OutboxEvent, Long> {
    List<OutboxEvent> findByStatusOrderByIdAsc(String status, Pageable pageable);
    List<OutboxEvent> findAllByOrderByIdDesc(Pageable pageable);
    long countByStatus(String status);
}
