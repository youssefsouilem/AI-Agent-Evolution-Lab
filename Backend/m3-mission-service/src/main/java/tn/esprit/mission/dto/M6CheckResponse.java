package tn.esprit.mission.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record M6CheckResponse(Long id, Long executionId, Long agentId, Long agentVersionId,
    Boolean anomalyDetected, String severity, String reason, Boolean blocking, String source) {}
