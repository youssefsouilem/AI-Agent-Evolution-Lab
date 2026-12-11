package tn.esprit.agentservice.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.agentservice.config.CurrentUser;
import tn.esprit.agentservice.dto.*;
import tn.esprit.agentservice.entity.*;
import tn.esprit.agentservice.exception.ConflictException;
import tn.esprit.agentservice.repository.*;

@Service
public class AgentProvisioningService {
    private final AgentService agents;
    private final AgentVersionService versions;
    private final UserQuotaRepository quotas;
    private final AgentProvisioningBatchRepository batches;
    private final ObjectMapper mapper;

    public AgentProvisioningService(AgentService agents, AgentVersionService versions,
        UserQuotaRepository quotas, AgentProvisioningBatchRepository batches, ObjectMapper mapper) {
        this.agents=agents; this.versions=versions; this.quotas=quotas; this.batches=batches; this.mapper=mapper;
    }

    @Transactional
    public JsonNode provision(ProvisionAgentsRequest request, CurrentUser caller) {
        // One owner lock serializes confirmations, including repeated HTTP requests.
        quotas.ensureRow(caller.id());
        quotas.findByOwnerIdForUpdate(caller.id()).orElseThrow();
        try {
            String key=caller.id()+":"+request.proposalId();
            String hash=HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                .digest(mapper.writeValueAsString(request).getBytes(StandardCharsets.UTF_8)));
            var previous=batches.findById(key);
            if (previous.isPresent()) {
                if (!previous.get().getRequestHash().equals(hash))
                    throw new ConflictException("Cette confirmation a déjà été utilisée pour une autre proposition.");
                return mapper.readTree(previous.get().getResponseJson());
            }
            if (request.agents().stream().map(ProvisionAgentsRequest.Blueprint::key).distinct().count()!=request.agents().size())
                throw new ConflictException("Les références des nouveaux agents doivent être uniques.");
            // Automatic batches always respect user quota, even when called by an administrator.
            var owner=new CurrentUser(caller.id(),false);
            var created=mapper.createObjectNode();
            var configuration=new ConfigurationDto(0.4,2048,"concise",3,60,List.of());
            for (var spec:request.agents()) {
                // Reuse an exact configuration from an earlier proposal, never just a similar name.
                var reusable=agents.list(owner,false).stream()
                    .filter(agent -> AgentStatus.ACTIVE.equals(agent.status()) && agent.name().equalsIgnoreCase(spec.name())
                        && Objects.equals(agent.description(),spec.description()))
                    .flatMap(agent -> versions.list(agent.id(),owner).stream()
                        .filter(version -> version.active() && Objects.equals(version.provider(),spec.provider())
                            && Objects.equals(version.model(),spec.model()) && Objects.equals(version.systemPrompt(),spec.systemPrompt())
                            && Objects.equals(version.configuration(),configuration))
                        .map(version -> Map.entry(agent.id(),version.id())))
                    .findFirst();
                if(reusable.isPresent()) {
                    created.putObject(spec.key()).put("agentId",reusable.get().getKey().toString())
                        .put("agentVersionId",reusable.get().getValue().toString());
                    continue;
                }
                var agent=agents.create(new AgentRequest(spec.name(),spec.description(),AgentStatus.ACTIVE),owner);
                var version=versions.create(agent.id(),new VersionRequest(spec.provider(),spec.model(),
                    spec.systemPrompt(),"Création automatique pour un workflow M3",configuration,null,"USER",null,null),owner);
                versions.activate(agent.id(),version.id(),owner);
                created.putObject(spec.key()).put("agentId",agent.id().toString()).put("agentVersionId",version.id().toString());
            }
            var batch=new AgentProvisioningBatch(); batch.setId(key); batch.setRequestHash(hash);
            batch.setResponseJson(mapper.writeValueAsString(created)); batches.save(batch);
            return created;
        } catch (com.fasterxml.jackson.core.JsonProcessingException | java.security.NoSuchAlgorithmException error) {
            throw new IllegalStateException("Impossible d'enregistrer la création groupée des agents.",error);
        }
    }
}
