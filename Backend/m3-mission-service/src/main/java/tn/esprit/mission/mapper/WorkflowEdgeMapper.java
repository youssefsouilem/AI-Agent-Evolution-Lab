package tn.esprit.mission.mapper;

import tn.esprit.mission.entity.WorkflowEdge;
import tn.esprit.mission.dto.WorkflowEdgeResponse;

/** Conversion explicite de l'entité vers le contrat REST. */
public final class WorkflowEdgeMapper {
    private WorkflowEdgeMapper() {}
    public static WorkflowEdgeResponse toResponse(WorkflowEdge entity) {
        return new WorkflowEdgeResponse(
            entity.isCorrection(),
            entity.getId(),
            entity.getMissionId(),
            entity.getSourceStepId(),
            entity.getTargetStepId(),
            entity.getConditionLabel());
    }
}
