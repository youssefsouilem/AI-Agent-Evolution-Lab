package tn.esprit.mission.mapper;

import tn.esprit.mission.entity.MissionStepExecution;
import tn.esprit.mission.dto.MissionStepExecutionResponse;

/** Conversion explicite de l'entité vers le contrat REST. */
public final class MissionStepExecutionMapper {
    private MissionStepExecutionMapper() {}
    public static MissionStepExecutionResponse toResponse(MissionStepExecution entity) {
        return new MissionStepExecutionResponse(
            entity.getId(),
            entity.getMissionExecutionId(),
            entity.getMissionStepId(),
            entity.getStatus(),
            entity.getStartedAt(),
            entity.getFinishedAt(),
            entity.getOutput(),
            entity.getErrorMessage(),
            entity.getTokensUsed(),
            entity.getAttemptNumber());
    }
}
