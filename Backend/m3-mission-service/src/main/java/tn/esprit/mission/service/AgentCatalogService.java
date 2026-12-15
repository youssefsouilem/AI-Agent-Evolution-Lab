package tn.esprit.mission.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import feign.FeignException;
import java.io.IOException;
import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import tn.esprit.mission.client.AgentClient;
import tn.esprit.mission.dto.AgentDTO;
import tn.esprit.mission.exception.AgentCatalogUnavailableException;
import tn.esprit.mission.exception.ResourceNotFoundException;

@Service
public class AgentCatalogService {
    @Autowired
    private AgentClient agentServiceClient;

    @Autowired
    private ObjectMapper objectMapper;

    @Value("${m1.enabled:false}")
    private boolean m1Enabled;

    public List<AgentDTO> getAgents() {
        if (!m1Enabled) return mockAgents();
        try {
            List<AgentDTO> agents = agentServiceClient.findAll();
            if (agents == null) throw new IllegalArgumentException("Catalogue absent");
            return agents.stream().map(this::withVersions).toList();
        } catch (FeignException | IllegalArgumentException error) {
            throw unavailable(error);
        }
    }

    public AgentDTO getAgentById(Long id) {
        if (!m1Enabled) {
            return mockAgents().stream().filter(agent -> id.equals(agent.getId()))
                .findFirst().orElseThrow(() -> new ResourceNotFoundException("Agent introuvable : " + id));
        }
        try {
            return withVersions(agentServiceClient.findById(id));
        } catch (FeignException.NotFound error) {
            throw new ResourceNotFoundException("Agent introuvable : " + id);
        } catch (FeignException | IllegalArgumentException error) {
            throw unavailable(error);
        }
    }

    private AgentDTO withVersions(AgentDTO agent) {
        if (agent == null || agent.getId() == null || agent.getName() == null) {
            throw new IllegalArgumentException("Agent sans identifiant ou nom");
        }
        if (agent.getVersions() == null) {
            agent.setVersions(agentServiceClient.findVersionsByAgentId(agent.getId()));
        }
        if (agent.getVersions() == null) throw new IllegalArgumentException("Versions absentes");
        return agent;
    }

    private List<AgentDTO> mockAgents() {
        try (var input = new ClassPathResource("mocks/agents.json").getInputStream()) {
            return objectMapper.readValue(input, new TypeReference<List<AgentDTO>>() {});
        } catch (IOException error) {
            throw new IllegalStateException("Impossible de lire le catalogue simule des agents.", error);
        }
    }

    private AgentCatalogUnavailableException unavailable(Exception cause) {
        return new AgentCatalogUnavailableException(
            "Catalogue M1 inaccessible ou incompatible. Verifiez M1, son adresse et le contrat JSON.", cause);
    }
}
