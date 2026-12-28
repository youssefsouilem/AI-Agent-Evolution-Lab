package tn.esprit.mission.mapper;

import tn.esprit.mission.entity.MissionExecution;
import tn.esprit.mission.dto.MissionExecutionResponse;

/** Conversion explicite de l'entité vers le contrat REST. */
public final class MissionExecutionMapper {
    private MissionExecutionMapper() {}
    public static MissionExecutionResponse toResponse(MissionExecution entity) {
        return new MissionExecutionResponse(
            entity.getMonitoringDiagnostic(),
            entity.getMonitoringError(),
            entity.getOrchestratorRequest(),
            entity.getOrchestratorState(),
            entity.getCandidateResult(),
            entity.getMetricsSource(),
            entity.getPublicationStatus(),
            entity.getId(),
            entity.getMissionId(),
            entity.getStatus(),
            entity.getStartedAt(),
            entity.getRequestedAt(),
            entity.getFinishedAt(),
            entity.getFinalResult(),
            entity.getTotalTokensUsed(),
            entity.getErrorMessage(),
            entity.getAttemptsUsed());
    }
}
