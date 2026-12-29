package tn.esprit.evolutionlab.m5.client;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;
import java.util.Map;

/** Ce que M5 demande à M1 (service des agents). */
public interface M1Client {
    record AgentRef(@Schema(example = "1") long id, @Schema(example = "Agent ventes") String name) {}
    record VersionRef(@Schema(example = "3") long id, @Schema(example = "Version 1 (active)") String label) {}

    List<AgentRef> agents();
    List<VersionRef> versions(long agentId);
    /** Réglages optimisables d'une version : name, type, min/max ou choices, current, description. 404 si inconnu. */
    List<Map<String, Object>> catalog(long agentId, long versionId);
    /** Crée une nouvelle version SANS l'activer. Retourne son identifiant. */
    long createVersion(long agentId, long basedOnVersionId, long studyId, Map<String, Object> params);
    void activate(long agentId, long versionId);
    boolean ping();
}
