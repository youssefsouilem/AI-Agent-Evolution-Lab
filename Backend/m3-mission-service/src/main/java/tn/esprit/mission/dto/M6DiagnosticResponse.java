package tn.esprit.mission.dto;

import tn.esprit.mission.enums.AnomalySeverity;

public record M6DiagnosticResponse(
    Boolean anomalyDetected,
    AnomalySeverity severity,
    String reason,
    Boolean blocking,
    String assessmentSource,
    Integer checkedAgents
) {
    public M6DiagnosticResponse(Boolean detected, AnomalySeverity severity, String reason, Boolean blocking) {
        this(detected, severity, reason, blocking, null, null);
    }
}
