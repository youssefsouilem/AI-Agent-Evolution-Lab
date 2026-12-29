package tn.esprit.mission.service;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import tn.esprit.mission.dto.*;
import tn.esprit.mission.entity.WorkflowProposal;
import tn.esprit.mission.enums.NodeType;
import tn.esprit.mission.repository.*;

@Service
public class AutomaticWorkflowService {
    private final MissionService missions;
    private final MissionExecutionRepository executions;
    private final AgentCatalogService catalogue;
    private final OrchestratorClient engine;
    private final M1ProvisioningClient m1;
    private final WorkflowService workflows;
    private final WorkflowProposalRepository proposals;
    private final OrchestrationSettingsService settings;
    private final ObjectMapper mapper;
    private final String routerId,routerVersion,provider,model;
    public AutomaticWorkflowService(MissionService missions,MissionExecutionRepository executions,
        AgentCatalogService catalogue,OrchestratorClient engine,M1ProvisioningClient m1,WorkflowService workflows,
        WorkflowProposalRepository proposals,OrchestrationSettingsService settings,ObjectMapper mapper,
        @Value("${ai.router-agent-id:}") String routerId,@Value("${ai.router-version-id:}") String routerVersion,
        @Value("${ai.provisioning.provider:openrouter}") String provider,
        @Value("${ai.provisioning.model:openai/gpt-4o-mini}") String model) {
        this.missions=missions;this.executions=executions;this.catalogue=catalogue;this.engine=engine;this.m1=m1;
        this.workflows=workflows;this.proposals=proposals;this.settings=settings;this.mapper=mapper;
        this.routerId=routerId;this.routerVersion=routerVersion;this.provider=provider;this.model=model;
    }
    private void editable(Long id) {
        missions.get(id);
        if(!executions.findByMissionIdOrderByIdDesc(id).isEmpty())
            throw new IllegalArgumentException("Cette mission a déjà été exécutée. Dupliquez-la avant de modifier son workflow.");
    }
    private Set<String> allowed(List<AgentDTO> agents) {
        var result=new HashSet<String>();
        for(var agent:agents) if("ACTIVE".equals(agent.getStatus()) && agent.getVersions()!=null)
            for(var version:agent.getVersions()) if(Boolean.TRUE.equals(version.active())) result.add(agent.getId()+":"+version.id());
        return result;
    }
    public JsonNode propose(Long id,String instruction,WorkflowRequest canvas) {
        return propose(id,instruction,canvas,List.of());
    }
    public JsonNode propose(Long id,String instruction,WorkflowRequest canvas,List<Map<String,String>> history) {
        editable(id);String creator=m1.callerKey();
        var agents=catalogue.getAgents();var allowed=allowed(agents);var limits=settings.get();
        if(!engine.enabled() || !allowed.contains(routerId+":"+routerVersion))
            throw new IllegalArgumentException("Le routeur automatique n’est pas disponible. Vérifiez sa configuration dans M1.");
        if(canvas.steps().size()>limits.maxSteps() || canvas.edges().size()>200)
            throw new IllegalArgumentException("Le canvas dépasse les limites autorisées.");
        if(canvas.steps().stream().filter(step -> step.nodeType()==NodeType.START).count()>1
            || canvas.steps().stream().filter(step -> step.nodeType()==NodeType.END).count()>1)
            throw new IllegalArgumentException("Le workflow automatique accepte un seul début et une seule sortie.");
        if(canvas.steps().stream().anyMatch(step -> step.nodeType()==NodeType.CONDITION)
            || canvas.edges().stream().anyMatch(edge -> canvas.edges().stream().filter(other -> Objects.equals(other.sourceStepOrder(),edge.sourceStepOrder())).count()>1))
            throw new IllegalArgumentException("La modification automatique est actuellement séquentielle. Conservez les branches et conditions dans le mode manuel.");
        int controls=(int)canvas.steps().stream().filter(step -> step.nodeType()!=NodeType.AGENT).count();
        int capacity=limits.maxSteps()-controls;
        if(capacity<1) throw new IllegalArgumentException("Aucune place disponible pour un agent dans le workflow.");
        var publicCatalogue=new ArrayList<Map<String,Object>>();
        for(var agent:agents) {
            if(!"ACTIVE".equals(agent.getStatus()) || agent.getVersions()==null || agent.getId().toString().equals(routerId)) continue;
            var versions=agent.getVersions().stream().filter(v -> Boolean.TRUE.equals(v.active())).map(v -> Map.of(
                "id",v.id().toString(),"model",Objects.toString(v.model(),""),"systemPrompt",Objects.toString(v.systemPrompt(),""))).toList();
            if(!versions.isEmpty()) publicCatalogue.add(Map.of("id",agent.getId().toString(),"name",agent.getName(),
                "description",Objects.toString(agent.getDescription(),""),"versions",versions));
        }
        var plan=engine.design(Map.of("mission_id",id,"instruction",instruction,"canvas",canvas,"history",history,
            "router_agent_id",routerId,"router_version_id",routerVersion,"catalogue",publicCatalogue,
            "max_steps",capacity,"max_new_agents",Math.min(10,capacity)));
        if(plan!=null && plan.path("requiresClarification").asBoolean(false)) {
            text(plan,"reply",2000);
            if(!plan.path("steps").isArray() || !plan.path("steps").isEmpty()
                || !plan.path("newAgents").isArray() || !plan.path("newAgents").isEmpty())
                throw new IllegalArgumentException("Une clarification ne doit pas modifier le workflow.");
            return mapper.createObjectNode().put("requiresClarification",true).put("reply",plan.get("reply").asText());
        }
        validate(plan,allowed,capacity);
        String objective=instruction.trim();
        var original=missions.get(id).getObjective();
        if(!canvas.steps().isEmpty() && MissionService.hasDefinedObjective(original) && !original.equals(objective)) {
            String combined=original+"\nDemande complémentaire : "+objective;
            objective=combined.length()<=4000 ? combined : original;
        }
        if(!MissionService.hasDefinedObjective(objective)) return mapper.createObjectNode()
            .put("requiresClarification",true).put("reply","Décrivez ce que les agents doivent réaliser : une question précise ou une tâche avec le résultat attendu.");
        ((ObjectNode)plan).put("missionObjective",objective);
        ((ObjectNode)plan).put("baselineObjective",original);
        var proposal=new WorkflowProposal();proposal.id=UUID.randomUUID().toString();proposal.missionId=id;
        proposal.creator=creator;proposal.planJson=plan.toString();proposal.canvasJson=mapper.valueToTree(canvas).toString();
        proposal.baselineJson=mapper.valueToTree(workflows.get(id)).toString();proposals.save(proposal);
        return mapper.createObjectNode().put("proposalId",proposal.id).put("provider",provider).put("model",model).set("plan",plan);
    }
    public JsonNode apply(Long id,String proposalId) {
        editable(id);
        var proposal=proposals.findById(proposalId).orElseThrow(() -> new IllegalArgumentException("Proposition introuvable. Générez une nouvelle proposition."));
        if(!proposal.missionId.equals(id) || !proposal.creator.equals(m1.callerKey()))
            throw new org.springframework.security.access.AccessDeniedException("Cette proposition n’appartient pas à cette mission ou à cet utilisateur.");
        try {
            if(proposal.resultJson!=null) return mapper.readTree(proposal.resultJson);
            if(!Objects.equals(proposal.baselineJson,mapper.valueToTree(workflows.get(id)).toString()))
                throw new IllegalArgumentException("Le workflow enregistré a changé depuis la proposition. Générez une nouvelle proposition pour conserver ces modifications.");
            var plan=mapper.readTree(proposal.planJson);var limits=settings.get();
            if(plan.has("baselineObjective") && !Objects.equals(plan.path("baselineObjective").asText(null),missions.get(id).getObjective()))
                throw new IllegalArgumentException("L’objectif a changé pendant la génération. Renvoyez votre demande pour conserver la nouvelle tâche.");
            var canvas=mapper.treeToValue(mapper.readTree(proposal.canvasJson),WorkflowRequest.class);
            int controls=(int)canvas.steps().stream().filter(step -> step.nodeType()!=NodeType.AGENT).count();
            validate(plan,allowed(catalogue.getAgents()),limits.maxSteps()-controls);
            String objective=plan.path("missionObjective").asText(missions.get(id).getObjective());
            MissionService.requireObjective(objective);
            JsonNode created=mapper.createObjectNode();
            if(!plan.path("newAgents").isEmpty()) {
                var request=mapper.createObjectNode().put("proposalId",proposal.id);var specs=request.putArray("agents");
                for(var spec:plan.path("newAgents")) {
                    var item=spec.deepCopy();((ObjectNode)item).put("provider",provider).put("model",model);specs.add(item);
                }
                created=m1.provision(request);
            }
            var request=mapper.createObjectNode();var steps=request.putArray("steps");var edges=request.putArray("edges");
            int index=0;
            for(var original:canvas.steps()) if(original.nodeType()==NodeType.START) {
                var node=(ObjectNode)mapper.valueToTree(original);node.put("stepOrder",index++);steps.add(node);
            }
            var copiedOrders=new HashSet<Integer>();
            for(var spec:plan.path("steps")) {
                var reference=spec.hasNonNull("agentKey") ? created.path(spec.get("agentKey").asText()) : spec;
                String agentId=reference.path("agentId").asText(),versionId=reference.path("agentVersionId").asText();
                if(!agentId.matches("[1-9]\\d*") || !versionId.matches("[1-9]\\d*")) throw new IllegalArgumentException("Références des agents créés invalides.");
                var node=steps.addObject().put("name",spec.path("name").asText()).put("stepOrder",index).put("nodeType","AGENT")
                    .put("agentId",agentId).put("agentVersionId",versionId).put("instruction",spec.path("instruction").asText())
                    .put("agentRole",spec.path("name").asText()).put("maxRetries",limits.maxRetries())
                    .put("positionX",120+(index%3)*340).put("positionY",140+(index/3)*220);
                canvas.steps().stream().filter(old -> old.nodeType()==NodeType.AGENT && !copiedOrders.contains(old.stepOrder())
                    && Objects.equals(old.name(),spec.path("name").asText()) && Objects.equals(old.agentId(),agentId)
                    && Objects.equals(old.agentVersionId(),versionId)).findFirst().ifPresent(old -> {
                        if(old.inputMapping()!=null) node.put("inputMapping",old.inputMapping());
                        if(old.expectedOutput()!=null) node.put("expectedOutput",old.expectedOutput());
                        if(old.agentRole()!=null) node.put("agentRole",old.agentRole());
                        copiedOrders.add(old.stepOrder());
                    });
                index++;
            }
            for(var original:canvas.steps()) if(original.nodeType()==NodeType.END) {
                var node=(ObjectNode)mapper.valueToTree(original);node.put("stepOrder",index++);steps.add(node);
            }
            for(int i=1;i<steps.size();i++) edges.addObject().put("sourceStepOrder",i-1).put("targetStepOrder",i);
            var result=mapper.valueToTree(workflows.replace(id,mapper.treeToValue(request,WorkflowRequest.class),objective));
            proposal.resultJson=result.toString();proposals.save(proposal);return result;
        } catch(com.fasterxml.jackson.core.JsonProcessingException error) {
            throw new IllegalArgumentException("Proposition automatique invalide.");
        }
    }
    private void validate(JsonNode plan,Set<String> allowed,int maxSteps) {
        if(plan==null || !plan.path("newAgents").isArray() || !plan.path("steps").isArray()
            || plan.path("newAgents").size()>10 || plan.path("steps").isEmpty() || plan.path("steps").size()>maxSteps)
            throw new IllegalArgumentException("La proposition automatique dépasse les limites autorisées.");
        var keys=new HashSet<String>();var used=new HashSet<String>();
        for(var spec:plan.path("newAgents")) {
            String key=spec.path("key").asText();
            if(!key.matches("[a-z][a-z0-9_-]{0,49}") || !keys.add(key)) throw new IllegalArgumentException("Référence de nouvel agent invalide ou dupliquée.");
            text(spec,"name",160);text(spec,"description",255);text(spec,"systemPrompt",4000);
        }
        for(var step:plan.path("steps")) {
            text(step,"name",160);text(step,"instruction",4000);
            if(step.hasNonNull("agentKey")) {
                String key=step.get("agentKey").asText();
                if(!keys.contains(key) || step.hasNonNull("agentId") || step.hasNonNull("agentVersionId")) throw new IllegalArgumentException("Référence de création ambiguë.");
                used.add(key);
            } else if(!allowed.contains(step.path("agentId").asText()+":"+step.path("agentVersionId").asText())
                || routerId.equals(step.path("agentId").asText())) throw new IllegalArgumentException("Agent de travail absent ou version inactive.");
        }
        if(!keys.equals(used)) throw new IllegalArgumentException("La proposition crée un agent qui n’est utilisé dans aucune étape.");
    }
    private void text(JsonNode node,String field,int max) {
        if(!node.path(field).isTextual() || node.get(field).asText().isBlank() || node.get(field).asText().length()>max)
            throw new IllegalArgumentException("Champ de proposition invalide : "+field);
    }
}
