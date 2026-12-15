package com.aiagentlab.benchmark.service;

import com.aiagentlab.benchmark.domain.ApprovalRequest;
import com.aiagentlab.benchmark.domain.RequestStatus;
import com.aiagentlab.benchmark.domain.RequestType;
import com.aiagentlab.benchmark.repository.ApprovalRequestRepository;
import com.aiagentlab.benchmark.repository.BenchmarkRepository;
import com.aiagentlab.benchmark.web.ApiException;
import com.aiagentlab.benchmark.web.dto.RequestView;
import java.time.Instant;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Demandes de validation / suppression faites par un utilisateur et décidées par l'administrateur. */
@Service
public class ApprovalService {

    private final ApprovalRequestRepository requests;
    private final BenchmarkRepository benchmarks;
    private final BenchmarkService benchmarkService;

    public ApprovalService(ApprovalRequestRepository requests, BenchmarkRepository benchmarks,
                           BenchmarkService benchmarkService) {
        this.requests = requests;
        this.benchmarks = benchmarks;
        this.benchmarkService = benchmarkService;
    }

    @Transactional
    public RequestView create(Long benchmarkId, RequestType type, String user) {
        if (!benchmarks.existsById(benchmarkId)) {
            throw ApiException.notFound("BENCHMARK_NOT_FOUND", "Benchmark introuvable : " + benchmarkId);
        }
        if (requests.existsByBenchmarkIdAndTypeAndStatus(benchmarkId, type, RequestStatus.PENDING)) {
            throw ApiException.conflict("REQUEST_ALREADY_PENDING", "Une demande identique est déjà en attente");
        }
        ApprovalRequest r = new ApprovalRequest();
        r.type = type;
        r.benchmarkId = benchmarkId;
        r.requestedBy = user;
        return RequestView.from(requests.save(r));
    }

    @Transactional(readOnly = true)
    public List<RequestView> list(RequestStatus status) {
        List<ApprovalRequest> all = status == null ? requests.findAllByOrderByIdDesc()
                : requests.findByStatusOrderByIdDesc(status);
        return all.stream().map(RequestView::from).toList();
    }

    /** Accepter une validation lance la règle des 25 % ; accepter une suppression efface le benchmark et ses demandes. */
    @Transactional
    public RequestView decide(Long id, boolean accept, String reason) {
        ApprovalRequest r = requests.findById(id)
                .orElseThrow(() -> ApiException.notFound("REQUEST_NOT_FOUND", "Demande introuvable : " + id));
        if (r.status != RequestStatus.PENDING) {
            throw ApiException.conflict("ALREADY_DECIDED", "Cette demande a déjà été traitée");
        }
        r.status = accept ? RequestStatus.ACCEPTED : RequestStatus.REFUSED;
        r.reason = reason;
        r.decidedAt = Instant.now();
        requests.save(r);
        RequestView view = RequestView.from(r);
        if (accept) {
            if (r.type == RequestType.VALIDATE) {
                benchmarkService.validate(r.benchmarkId);
            } else {
                benchmarkService.delete(r.benchmarkId);
            }
        }
        return view;
    }
}
