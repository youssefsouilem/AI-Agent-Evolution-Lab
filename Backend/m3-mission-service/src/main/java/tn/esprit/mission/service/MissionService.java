package tn.esprit.mission.service;

import java.util.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.mission.dto.MissionRequest;
import tn.esprit.mission.dto.MissionResponse;
import tn.esprit.mission.mapper.MissionMapper;
import tn.esprit.mission.entity.Mission;
import tn.esprit.mission.enums.ExecutionStatus;
import tn.esprit.mission.exception.ResourceNotFoundException;
import tn.esprit.mission.repository.*;
import tn.esprit.mission.producer.MissionProducer;

@Service
public class MissionService {

    private final MissionRepository missions;
    private final MissionStepRepository steps;
    private final WorkflowEdgeRepository edges;
    private final MissionParticipantRepository participants;
    private final MissionExecutionRepository executions;
    private final MissionProducer missionProducer;
    private final boolean notificationsEnabled;
    private final MissionEventPublisher eventPublisher;

    public MissionService(
        MissionRepository missions,
        MissionStepRepository steps,
        WorkflowEdgeRepository edges,
        MissionParticipantRepository participants,
        MissionExecutionRepository executions,
        MissionProducer missionProducer,
        @Value("${notifications.enabled:false}") boolean notificationsEnabled,
        MissionEventPublisher eventPublisher
    ) {
        this.missions = missions;
        this.steps = steps;
        this.edges = edges;
        this.participants = participants;
        this.executions = executions;
        this.missionProducer = missionProducer;
        this.notificationsEnabled = notificationsEnabled;
        this.eventPublisher = eventPublisher;
    }

    @Transactional
    public MissionResponse create(MissionRequest request) {
        return MissionMapper.toResponse(createEntity(request));
    }

    private Mission createEntity(MissionRequest request) {
        Mission mission = new Mission();
        apply(mission, request);
        Mission savedMission = missions.save(mission);
        eventPublisher.enqueueCreated(savedMission);
        String message = "Nouvelle mission disponible : " + savedMission.getName();
        if (notificationsEnabled) {
            Runnable notify = () -> {
                try {
                    missionProducer.envoyerNotification(message);
                } catch (org.springframework.amqp.AmqpException unavailable) {
                    org.slf4j.LoggerFactory.getLogger(MissionService.class)
                        .warn("Notification texte indisponible; l'événement structuré reste dans l'outbox.");
                }
            };
            if (org.springframework.transaction.support.TransactionSynchronizationManager.isSynchronizationActive()) {
                org.springframework.transaction.support.TransactionSynchronizationManager.registerSynchronization(
                    new org.springframework.transaction.support.TransactionSynchronization() {
                        @Override public void afterCommit() { notify.run(); }
                    });
            } else {
                notify.run();
            }
        }
        return savedMission;
    }

    @Transactional(readOnly = true)
    public Page<MissionResponse> list(String search, Pageable pageable) {
        if (MissionAccess.subject() != null && !MissionAccess.admin()) {
            return missions.findByOwnerIdAndNameContainingIgnoreCase(MissionAccess.subject(), search == null ? "" : search, pageable).map(MissionMapper::toResponse);
        }
        return (search == null || search.isBlank()
            ? missions.findAll(pageable)
            : missions.findByNameContainingIgnoreCase(search, pageable)).map(MissionMapper::toResponse);
    }

    @Transactional(readOnly = true)
    public MissionResponse findById(Long id) {
        return MissionMapper.toResponse(get(id));
    }

    /** Entité interne, utilisée par les autres services métier de M3. */
    @Transactional(readOnly = true)
    public Mission get(Long id) {
        var mission = missions
            .findById(id)
            .orElseThrow(() ->
                new ResourceNotFoundException("Mission introuvable : " + id)
            );
        MissionAccess.check(mission);
        return mission;
    }

    @Transactional
    public MissionResponse update(Long id, MissionRequest request) {
        Mission mission = get(id);
        apply(mission, request);
        // Déclenche @PreUpdate avant de figer updatedAt dans le DTO de réponse.
        return MissionMapper.toResponse(missions.saveAndFlush(mission));
    }

    public static boolean hasDefinedObjective(String objective) {
        if(objective==null) return false;
        String value=objective.trim().toLowerCase(java.util.Locale.ROOT);
        return !value.isBlank() && !java.util.Set.of("mission à définir","mission a definir","objectif à définir").contains(value)
            && !value.matches("\\p{L}+") && !value.matches("(\\p{L})\\1+");
    }

    public static void requireObjective(String objective) {
        if(!hasDefinedObjective(objective)) throw new IllegalArgumentException(
            "Décrivez la tâche à réaliser dans l’objectif de la mission avant de lancer l’exécution.");
    }

    @Transactional
    public Mission getForUpdate(Long id) {
        var mission = missions.findByIdForUpdate(id).orElseThrow(() ->
            new ResourceNotFoundException("Mission introuvable : " + id)
        );
        MissionAccess.check(mission);
        return mission;
    }

    @Transactional
    public void delete(Long id) {
        getForUpdate(id);
        if (
            !executions.findByMissionIdOrderByIdDesc(id).isEmpty()
        ) throw new tn.esprit.mission.exception.ExecutionConflictException(
            "Cette mission a des executions : suppression refusee pour conserver l'historique."
        );
        edges.deleteByMissionId(id);
        steps.deleteByMissionId(id);
        participants.deleteByMissionId(id);
        missions.deleteById(id);
    }

    @Transactional
    public MissionResponse duplicate(Long id) {
        Mission original = get(id);
        String suffix = " (copie)";
        String name = original.getName();
        if (name.length() > 160 - suffix.length()) {
            name = name.substring(0, 160 - suffix.length());
        }
        MissionRequest copy = new MissionRequest(
            name + suffix,
            original.getObjective(),
            original.getSelectionMode(),
            original.getMaxAttempts(),
            original.getOwnerId()
        );
        Mission result = createEntity(copy);
        result.setWorkflowObjective(original.getWorkflowObjective());
        var oldSteps = steps.findByMissionIdOrderByStepOrderAsc(id);
        Map<Long, Long> idMap = new HashMap<>();
        for (var step : oldSteps) {
            var next = new tn.esprit.mission.entity.MissionStep();
            next.setMissionId(result.getId());
            next.setName(step.getName());
            next.setStepOrder(step.getStepOrder());
            next.setNodeType(step.getNodeType());
            next.setAgentId(step.getAgentId());
            next.setAgentVersionId(step.getAgentVersionId());
            next.setInstruction(step.getInstruction());
            next.setInputMapping(step.getInputMapping());
            next.setExpectedOutput(step.getExpectedOutput());
            next.setPositionX(step.getPositionX());
            next.setPositionY(step.getPositionY());
            next.setMaxRetries(step.getMaxRetries());
            next.setConditionVariable(step.getConditionVariable());
            next.setConditionOperator(step.getConditionOperator());
            next.setConditionExpected(step.getConditionExpected());
            next.setConditionSampleValue(step.getConditionSampleValue());
            next.setAgentRole(step.getAgentRole());
            next = steps.save(next);
            idMap.put(step.getId(), next.getId());
        }
        for (var edge : edges.findByMissionId(id)) {
            var next = new tn.esprit.mission.entity.WorkflowEdge();
            next.setMissionId(result.getId());
            next.setSourceStepId(idMap.get(edge.getSourceStepId()));
            next.setTargetStepId(idMap.get(edge.getTargetStepId()));
            next.setConditionLabel(edge.getConditionLabel());
            next.setCorrection(edge.isCorrection());
            edges.save(next);
        }
        for (var participant : participants.findByMissionId(id)) {
            var next = new tn.esprit.mission.entity.MissionParticipant();
            next.setMissionId(result.getId());
            next.setAgentId(participant.getAgentId());
            next.setAgentVersionId(participant.getAgentVersionId());
            next.setRole(participant.getRole());
            participants.save(next);
        }
        return MissionMapper.toResponse(result);
    }

    private void apply(Mission m, MissionRequest r) {
        MissionMapper.updateEntity(m, r);
        if (MissionAccess.subject() == null) m.setOwnerId(r.ownerId());
        else if (m.getOwnerId() == null) m.setOwnerId(MissionAccess.subject());
    }
}
