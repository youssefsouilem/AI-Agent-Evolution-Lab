package tn.esprit.mission.mapper;

import tn.esprit.mission.entity.MissionStep;
import tn.esprit.mission.dto.MissionStepResponse;

/** Conversion explicite de l'entité vers le contrat REST. */
public final class MissionStepMapper {
    private MissionStepMapper() {}
    public static MissionStepResponse toResponse(MissionStep entity) {
        return new MissionStepResponse(
            entity.getPositionX(),
            entity.getPositionY(),
            entity.getMaxRetries(),
            entity.getConditionVariable(),
            entity.getConditionOperator(),
            entity.getConditionExpected(),
            entity.getConditionSampleValue(),
            entity.getAgentRole(),
            entity.getId(),
            entity.getMissionId(),
            entity.getName(),
            entity.getStepOrder(),
            entity.getNodeType(),
            entity.getAgentId(),
            entity.getAgentVersionId(),
            entity.getInstruction(),
            entity.getInputMapping(),
            entity.getExpectedOutput());
    }
}
