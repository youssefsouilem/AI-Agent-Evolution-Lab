package tn.esprit.evolutionlab.m5.client;

import tn.esprit.evolutionlab.m5.client.dto.AgentDTO;
import tn.esprit.evolutionlab.m5.client.dto.CreateVersionRequest;
import tn.esprit.evolutionlab.m5.client.dto.CreatedVersionDTO;
import tn.esprit.evolutionlab.m5.client.dto.VersionDTO;
import tn.esprit.evolutionlab.m5.client.feign.AgentServiceClient;

import java.util.List;
import java.util.Map;

/** Vrai M1, appelé de façon synchrone avec OpenFeign (AgentServiceClient). */
public class FeignM1Client implements M1Client {
    private static final String NAME = "Le service des agents";
    private final AgentServiceClient api;

    public FeignM1Client(AgentServiceClient api) { this.api = api; }

    @Override
    public List<AgentRef> agents() {
        List<AgentDTO> rows = Http.feign(NAME, api::findAgents);
        return rows == null ? List.of() : rows.stream().filter(a -> a.id() != null).map(a -> new AgentRef(a.id(), a.name())).toList();
    }

    @Override
    public List<VersionRef> versions(long agentId) {
        List<VersionDTO> rows = Http.feign(NAME, () -> api.findVersions(agentId));
        return rows == null ? List.of() : rows.stream().filter(v -> v.id() != null)
                .map(v -> new VersionRef(v.id(), v.label() != null ? v.label() : "Version " + v.id())).toList();
    }

    @Override
    public List<Map<String, Object>> catalog(long agentId, long versionId) {
        List<Map<String, Object>> rows = Http.feign(NAME, () -> api.findTunableParameters(agentId, versionId));
        return rows == null ? List.of() : rows;
    }

    @Override
    public long createVersion(long agentId, long basedOnVersionId, long studyId, Map<String, Object> params) {
        CreatedVersionDTO res = Http.feign(NAME, () -> api.createVersion(agentId,
                new CreateVersionRequest(basedOnVersionId, "M5", studyId, params)));
        if (res == null || res.value() == null) throw new IllegalStateException("Réponse inattendue de M1");
        return res.value();
    }

    @Override
    public void activate(long agentId, long versionId) {
        Http.feign(NAME, () -> { api.activateVersion(agentId, versionId); return null; });
    }

    @Override
    public boolean ping() {
        try {
            api.health();
            return true;
        } catch (Exception e) {
            return false;
        }
    }
}
