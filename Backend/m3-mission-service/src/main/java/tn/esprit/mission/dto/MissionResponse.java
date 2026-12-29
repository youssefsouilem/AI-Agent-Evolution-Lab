package tn.esprit.mission.dto;

import java.time.Instant;
import tn.esprit.mission.enums.*;

/** Réponse REST : aucune annotation de persistance, comme les DTO du TP. */
public class MissionResponse {
    private final String workflowObjective;
    private final Long id;
    private final String name;
    private final String objective;
    private final SelectionMode selectionMode;
    private final Integer maxAttempts;
    private final String ownerId;
    private final Instant createdAt;
    private final Instant updatedAt;

    public MissionResponse(String workflowObjective, Long id, String name, String objective, SelectionMode selectionMode, Integer maxAttempts, String ownerId, Instant createdAt, Instant updatedAt) {
        this.workflowObjective = workflowObjective;
        this.id = id;
        this.name = name;
        this.objective = objective;
        this.selectionMode = selectionMode;
        this.maxAttempts = maxAttempts;
        this.ownerId = ownerId;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }
    public String getWorkflowObjective() { return workflowObjective; }
    public Long getId() { return id; }
    public String getName() { return name; }
    public String getObjective() { return objective; }
    public SelectionMode getSelectionMode() { return selectionMode; }
    public Integer getMaxAttempts() { return maxAttempts; }
    public String getOwnerId() { return ownerId; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
