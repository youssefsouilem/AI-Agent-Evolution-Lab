package tn.esprit.evolutionlab.m5.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import tn.esprit.evolutionlab.m5.domain.Enums.StudyStatus;
import tn.esprit.evolutionlab.m5.domain.Enums.TrialStatus;
import tn.esprit.evolutionlab.m5.domain.Study;
import tn.esprit.evolutionlab.m5.domain.Trial;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Transforme une étude (+ ses essais) en la réponse JSON attendue par le frontend (contrat 7.4). */
public final class StudyView {
    private StudyView() {}

    public static Map<String, Object> of(Study s, List<Trial> trials, boolean admin, String mlflowUrl, ObjectMapper json) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", s.id);
        m.put("name", s.name);
        m.put("ownerId", s.ownerId);
        m.put("ownerName", s.ownerName);
        m.put("agentId", s.agentId);
        m.put("agentName", s.agentName);
        m.put("baseVersionId", s.baseVersionId);
        m.put("benchmarkId", s.benchmarkId);
        m.put("benchmarkName", s.benchmarkName);
        m.put("status", s.status);
        m.put("phase", s.phase);
        m.put("maxTrials", s.maxTrials);
        m.put("objective", s.objective);
        m.put("repeatsPerTrial", s.repeatsPerTrial);
        m.put("minSafetyScore", s.minSafetyScore);
        Map<String, Object> early = new LinkedHashMap<>();
        early.put("mode", s.earlyStopMode);
        if (s.earlyStopPatience != null) early.put("patience", s.earlyStopPatience);
        m.put("earlyStop", early);
        m.put("maxDurationMinutes", s.maxDurationMinutes);
        m.put("maxTotalTokens", s.maxTotalTokens);
        m.put("sampler", s.sampler);
        m.put("seed", s.seed);
        m.put("searchSpace", s.searchSpace);

        long done = trials.stream().filter(t -> t.number > 0 && (t.status == TrialStatus.COMPLETED || t.status == TrialStatus.REJECTED)).count();
        m.put("completedTrials", done);
        Trial base = trials.stream().filter(t -> t.number == 0 && t.status == TrialStatus.COMPLETED).findFirst().orElse(null);
        Trial best = BestService.bestTrial(trials).orElse(null);
        Trial last = trials.stream().filter(t -> t.number > 0 && t.status != TrialStatus.RUNNING && t.score != null)
                .reduce((a, b) -> a.number > b.number ? a : b).orElse(null);
        m.put("baselineScore", base == null ? null : base.score);
        m.put("bestScore", best == null ? null : best.score);
        m.put("bestTrialNumber", best == null ? null : best.number);
        m.put("bestSafetyScore", best == null ? null : best.safetyScore);
        m.put("lastScore", last == null ? null : last.score);

        m.put("stopReason", s.stopReason);
        m.put("failureReason", s.failureReason);
        m.put("lastApplyError", s.lastApplyError);
        boolean active = s.status == StudyStatus.PENDING || s.status == StudyStatus.RUNNING;
        m.put("convergence", active ? parse(s.convergenceJson, json) : null);
        m.put("createdAt", s.createdAt);
        m.put("startedAt", s.startedAt);
        m.put("finishedAt", s.finishedAt);
        if (admin && mlflowUrl != null && !mlflowUrl.isBlank()) {
            m.put("mlflowUrl", mlflowUrl + "/#/experiments?searchFilter=m5-study-" + s.id);
        }
        return m;
    }

    private static Object parse(String text, ObjectMapper json) {
        if (text == null) return null;
        try {
            return json.readValue(text, new TypeReference<Map<String, Object>>() {});
        } catch (Exception e) {
            return null;
        }
    }
}
