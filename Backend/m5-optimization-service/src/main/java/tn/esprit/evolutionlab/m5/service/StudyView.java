package tn.esprit.evolutionlab.m5.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import tn.esprit.evolutionlab.m5.domain.Enums.StudyStatus;
import tn.esprit.evolutionlab.m5.domain.Enums.TrialStatus;
import tn.esprit.evolutionlab.m5.domain.Study;
import tn.esprit.evolutionlab.m5.domain.Trial;
import tn.esprit.evolutionlab.m5.web.dto.StudyResponse;
import tn.esprit.evolutionlab.m5.web.dto.StudyResponse.EarlyStopResponse;

import java.util.List;
import java.util.Map;

/** Transforme une étude (+ ses essais) en la réponse JSON attendue par le frontend (contrat 7.4). */
public final class StudyView {
    private StudyView() {}

    public static StudyResponse of(Study s, List<Trial> trials, boolean admin, String mlflowUrl, ObjectMapper json) {
        // Avancement et scores, calculés à partir des essais (l'essai 0 = réglages de départ)
        long done = trials.stream().filter(t -> t.number > 0 && (t.status == TrialStatus.COMPLETED || t.status == TrialStatus.REJECTED)).count();
        Trial base = trials.stream().filter(t -> t.number == 0 && t.status == TrialStatus.COMPLETED).findFirst().orElse(null);
        Trial best = BestService.bestTrial(trials).orElse(null);
        Trial last = trials.stream().filter(t -> t.number > 0 && t.status != TrialStatus.RUNNING && t.score != null)
                .reduce((a, b) -> a.number > b.number ? a : b).orElse(null);

        boolean active = s.status == StudyStatus.PENDING || s.status == StudyStatus.RUNNING;
        boolean showMlflow = admin && mlflowUrl != null && !mlflowUrl.isBlank();

        return new StudyResponse(
                s.id, s.name, s.ownerId, s.ownerName,
                s.agentId, s.agentName, s.baseVersionId,
                s.benchmarkId, s.benchmarkName,
                s.status, s.phase,
                s.maxTrials, s.objective, s.repeatsPerTrial, s.minSafetyScore,
                new EarlyStopResponse(s.earlyStopMode, s.earlyStopPatience),
                s.maxDurationMinutes, s.maxTotalTokens, s.sampler, s.seed, s.searchSpace,
                done,
                base == null ? null : base.score,
                best == null ? null : best.score,
                best == null ? null : best.number,
                best == null ? null : best.safetyScore,
                last == null ? null : last.score,
                s.stopReason, s.failureReason, s.lastApplyError,
                active ? parse(s.convergenceJson, json) : null,
                s.createdAt, s.startedAt, s.finishedAt,
                showMlflow ? mlflowUrl + "/#/experiments?searchFilter=m5-study-" + s.id : null);
    }

    private static Map<String, Object> parse(String text, ObjectMapper json) {
        if (text == null) return null;
        try {
            return json.readValue(text, new TypeReference<Map<String, Object>>() {});
        } catch (Exception e) {
            return null;
        }
    }
}
