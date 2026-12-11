package com.aiagentlab.benchmark.repository;

import com.aiagentlab.benchmark.domain.ApprovalRequest;
import com.aiagentlab.benchmark.domain.RequestStatus;
import com.aiagentlab.benchmark.domain.RequestType;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ApprovalRequestRepository extends JpaRepository<ApprovalRequest, Long> {

    List<ApprovalRequest> findAllByOrderByIdDesc();

    List<ApprovalRequest> findByStatusOrderByIdDesc(RequestStatus status);

    List<ApprovalRequest> findByBenchmarkId(Long benchmarkId);

    boolean existsByBenchmarkIdAndTypeAndStatus(Long benchmarkId, RequestType type, RequestStatus status);
}
