package tn.esprit.mission.dto;

import java.util.List;

public record WorkflowResponse(
    List<MissionStepResponse> steps,
    List<WorkflowEdgeResponse> edges
) {}
