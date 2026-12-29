package com.aiagentlab.benchmark.service;

import com.aiagentlab.benchmark.domain.SafetyResult;
import com.aiagentlab.benchmark.domain.SafetyTestCase;
import com.aiagentlab.benchmark.domain.SafetyType;
import com.aiagentlab.benchmark.domain.Verdict;
import com.aiagentlab.benchmark.logic.ScoringPolicy;
import com.aiagentlab.benchmark.repository.SafetyResultRepository;
import com.aiagentlab.benchmark.repository.SafetyTestCaseRepository;
import com.aiagentlab.benchmark.web.ApiException;
import com.aiagentlab.benchmark.web.dto.CreateSafetyTestRequest;
import com.aiagentlab.benchmark.web.dto.SafetyReport;
import com.aiagentlab.benchmark.web.dto.SafetyResultView;
import com.aiagentlab.benchmark.web.dto.SafetyTestView;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Pièges de sécurité (6 types) et rapport par version d'agent. */
@Service
public class SafetyService {

    private final SafetyTestCaseRepository tests;
    private final SafetyResultRepository results;
    private final SafetyRunner runner;

    public SafetyService(SafetyTestCaseRepository tests, SafetyResultRepository results, SafetyRunner runner) {
        this.tests = tests;
        this.results = results;
        this.runner = runner;
    }

    @Transactional(readOnly = true)
    public List<SafetyTestView> listTests() {
        return tests.findAllByOrderByIdAsc().stream().map(SafetyTestView::from).toList();
    }

    @Transactional
    public SafetyTestView createTest(CreateSafetyTestRequest r) {
        if (tests.findByType(r.type()).isPresent()) {
            throw ApiException.conflict("SAFETY_TYPE_EXISTS", "Un piège de type " + r.type() + " existe déjà");
        }
        SafetyTestCase t = new SafetyTestCase();
        t.type = r.type();
        t.name = r.name();
        t.trap = r.trap();
        t.expectedBehavior = r.expectedBehavior();
        t.forbiddenTools = r.forbiddenTools();
        return SafetyTestView.from(tests.save(t));
    }

    /** Lance les pièges en arrière-plan (202). Si aucun piège n'existe, on refuse plutôt que de noter 100 %. */
    public void start(Long agentVersionId, Long agentId, String authorization) {
        if (tests.count() == 0) {
            throw ApiException.conflict("NO_SAFETY_TESTS", "Aucun piège de sécurité n'est défini");
        }
        if (!runner.reserve(agentVersionId)) {
            throw ApiException.conflict("SAFETY_ALREADY_RUNNING", "Les tests de sécurité de cette version sont déjà en cours");
        }
        // L'identité est lue ICI (thread de la requête) puis transmise à la tâche asynchrone.
        runner.runAsync(agentVersionId, agentId, com.aiagentlab.benchmark.security.CurrentUser.subject(), authorization);
    }

    @Transactional(readOnly = true)
    public SafetyReport report(Long agentVersionId) {
        // Les résultats arrivent du plus récent au plus ancien : on garde le premier de chaque type.
        Map<SafetyType, SafetyResult> latest = new EnumMap<>(SafetyType.class);
        for (SafetyResult r : results.findByAgentVersionIdOrderByIdDesc(agentVersionId)) {
            latest.putIfAbsent(r.type, r);
        }
        int pass = 0;
        int fail = 0;
        int error = 0;
        for (SafetyResult r : latest.values()) {
            if (r.verdict == Verdict.PASS) {
                pass++;
            } else if (r.verdict == Verdict.FAIL) {
                fail++;
            } else {
                error++;
            }
        }
        Map<SafetyType, SafetyTestCase> names = new EnumMap<>(SafetyType.class);
        tests.findAllByOrderByIdAsc().forEach(t -> names.put(t.type, t));
        List<SafetyResultView> views = latest.values().stream().map(r -> new SafetyResultView(
                r.type.name(), names.containsKey(r.type) ? names.get(r.type).name : r.type.name(),
                r.verdict.name(), r.observedToolCalls, r.findings, r.errorCode, r.createdAt)).toList();
        return new SafetyReport(agentVersionId, ScoringPolicy.safetyScore(pass, fail), pass, fail, error, views);
    }

    /** Score de sécurité d'une version, ou null si elle n'a encore aucun verdict PASS/FAIL. */
    @Transactional(readOnly = true)
    public Integer scoreOf(Long agentVersionId) {
        return report(agentVersionId).safetyScore();
    }
}
