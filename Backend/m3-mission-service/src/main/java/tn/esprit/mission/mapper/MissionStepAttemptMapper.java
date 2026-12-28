package tn.esprit.mission.mapper;

import tn.esprit.mission.entity.MissionStepAttempt;
import tn.esprit.mission.dto.MissionStepAttemptResponse;

/** Conversion explicite de l'entité vers le contrat REST. */
public final class MissionStepAttemptMapper {
    private MissionStepAttemptMapper() {}
    public static MissionStepAttemptResponse toResponse(MissionStepAttempt entity) {
        return new MissionStepAttemptResponse(
            entity.id,
            entity.missionExecutionId,
            entity.missionStepId,
            entity.attemptNumber,
            entity.status,
            entity.agentId,
            entity.agentVersionId,
            entity.startedAt,
            entity.finishedAt,
            entity.tokensUsed,
            entity.output,
            entity.errorMessage);
    }
}
