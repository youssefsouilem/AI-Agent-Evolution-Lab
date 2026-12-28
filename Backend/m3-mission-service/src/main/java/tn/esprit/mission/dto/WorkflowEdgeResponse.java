package tn.esprit.mission.dto;

import java.time.Instant;
import tn.esprit.mission.enums.*;

/** Réponse REST : aucune annotation de persistance, comme les DTO du TP. */
public class WorkflowEdgeResponse {
    private final boolean correction;
    private final Long id;
    private final Long missionId;
    private final Long sourceStepId;
    private final Long targetStepId;
    private final String conditionLabel;

    public WorkflowEdgeResponse(boolean correction, Long id, Long missionId, Long sourceStepId, Long targetStepId, String conditionLabel) {
        this.correction = correction;
        this.id = id;
        this.missionId = missionId;
        this.sourceStepId = sourceStepId;
        this.targetStepId = targetStepId;
        this.conditionLabel = conditionLabel;
    }
    public boolean isCorrection() { return correction; }
    public Long getId() { return id; }
    public Long getMissionId() { return missionId; }
    public Long getSourceStepId() { return sourceStepId; }
    public Long getTargetStepId() { return targetStepId; }
    public String getConditionLabel() { return conditionLabel; }
}
