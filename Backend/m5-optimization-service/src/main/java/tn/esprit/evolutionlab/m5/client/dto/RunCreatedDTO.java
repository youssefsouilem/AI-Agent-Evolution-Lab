package tn.esprit.evolutionlab.m5.client.dto;

/** Réponse 202 de M4 : { "runId": ... }. */
public record RunCreatedDTO(String runId, String id) {
    public String value() { return runId != null ? runId : id; }
}
