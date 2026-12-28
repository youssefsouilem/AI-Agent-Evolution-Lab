package tn.esprit.mission.mapper;

import tn.esprit.mission.entity.Mission;
import tn.esprit.mission.dto.MissionResponse;

/** Conversion explicite de l'entité vers le contrat REST. */
public final class MissionMapper {
    private MissionMapper() {}
    public static void updateEntity(Mission entity, tn.esprit.mission.dto.MissionRequest request) {
        entity.setName(request.name());
        entity.setObjective(request.objective());
        entity.setSelectionMode(request.selectionMode());
        entity.setMaxAttempts(request.maxAttempts());
    }
    public static MissionResponse toResponse(Mission entity) {
        return new MissionResponse(
            entity.getWorkflowObjective(),
            entity.getId(),
            entity.getName(),
            entity.getObjective(),
            entity.getSelectionMode(),
            entity.getMaxAttempts(),
            entity.getOwnerId(),
            entity.getCreatedAt(),
            entity.getUpdatedAt());
    }
}
