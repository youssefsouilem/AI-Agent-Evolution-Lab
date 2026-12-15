package com.aiagentlab.benchmark.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.aiagentlab.benchmark.domain.RequestStatus;
import com.aiagentlab.benchmark.service.ApprovalService;
import com.aiagentlab.benchmark.web.dto.DecisionRequest;
import com.aiagentlab.benchmark.web.dto.RequestView;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/requests")
@Tag(name = "Demandes d'approbation")
public class ApprovalController {

    private final ApprovalService approvals;

    public ApprovalController(ApprovalService approvals) {
        this.approvals = approvals;
    }

    @Operation(summary = "Lister les demandes")
    @GetMapping
    public List<RequestView> list(@RequestParam(required = false) RequestStatus status) {
        return approvals.list(status);
    }

    @Operation(summary = "Accepter ou refuser une demande (Admin)")
    @PostMapping("/{id}/decision")
    public RequestView decide(@PathVariable Long id, @Valid @RequestBody DecisionRequest body,
                              @RequestHeader(value = Roles.HEADER_ROLE, required = false) String role) {
        Roles.requireAdmin(role);
        return approvals.decide(id, body.accept(), body.reason());
    }
}
