package com.esprit.microservice.mcpsecurity.service;

import static com.esprit.microservice.mcpsecurity.service.ServeurMcpService.payload;

import com.esprit.microservice.mcpsecurity.dto.Dtos.AuthorizeRequest;
import com.esprit.microservice.mcpsecurity.dto.Dtos.AuthorizeResponse;
import com.esprit.microservice.mcpsecurity.dto.Dtos.AutorisationItem;
import com.esprit.microservice.mcpsecurity.dto.Dtos.PermissionsRequest;
import com.esprit.microservice.mcpsecurity.dto.Dtos.PermissionsResponse;
import com.esprit.microservice.mcpsecurity.entity.Autorisation;
import com.esprit.microservice.mcpsecurity.entity.EtatServeur;
import com.esprit.microservice.mcpsecurity.entity.OutilMCP;
import com.esprit.microservice.mcpsecurity.entity.PolitiqueAcces;
import com.esprit.microservice.mcpsecurity.exception.ApiException;
import com.esprit.microservice.mcpsecurity.repository.AutorisationRepository;
import com.esprit.microservice.mcpsecurity.repository.OutilMcpRepository;
import com.esprit.microservice.mcpsecurity.repository.PolitiqueAccesRepository;
import java.util.List;
import java.util.Optional;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Cœur de M2 : qui a le droit d'utiliser quel outil. Principe : tout ce qui n'est pas autorisé est refusé. */
@Service
public class PermissionService {

    private final OutilMcpRepository outils;
    private final AutorisationRepository autorisations;
    private final PolitiqueAccesRepository politiques;
    private final EventPublisher events;
    private final AgentValidationService agentValidation;

    public PermissionService(OutilMcpRepository outils, AutorisationRepository autorisations,
                             PolitiqueAccesRepository politiques, EventPublisher events,
                             AgentValidationService agentValidation) {
        this.agentValidation = agentValidation;
        this.outils = outils;
        this.autorisations = autorisations;
        this.politiques = politiques;
        this.events = events;
    }

    @Transactional(readOnly = true)
    public PermissionsResponse get(Long toolId) {
        findTool(toolId);
        List<Autorisation> list = autorisations.findByOutilId(toolId);
        Long politiqueId = list.stream()
                .map(Autorisation::getPolitique)
                .filter(p -> p != null)
                .map(PolitiqueAcces::getId)
                .findFirst()
                .orElseGet(() -> politiques.findAll().stream().map(PolitiqueAcces::getId).findFirst().orElse(null));
        List<AutorisationItem> items = list.stream()
                .map(a -> new AutorisationItem(a.getIdentifiantAgent(), a.isAutorisee()))
                .toList();
        return new PermissionsResponse(politiqueId, items);
    }

    @Transactional
    public PermissionsResponse save(Long toolId, PermissionsRequest request) {
        OutilMCP outil = findTool(toolId);
        PolitiqueAcces politique = request.politiqueId() == null ? null
                : politiques.findById(request.politiqueId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Politique introuvable : " + request.politiqueId()));

        for (AutorisationItem item : request.autorisations()) {
            if (Boolean.TRUE.equals(item.autorisee())) {
                agentValidation.ensureExists(item.identifiantAgent()); // appel OpenFeign vers M1
            }
            Autorisation a = autorisations.findByOutilIdAndIdentifiantAgent(toolId, item.identifiantAgent())
                    .orElseGet(() -> {
                        Autorisation n = new Autorisation();
                        n.setOutil(outil);
                        n.setIdentifiantAgent(item.identifiantAgent());
                        return n;
                    });
            a.setPolitique(politique);
            a.setAutorisee(item.autorisee());
            autorisations.save(a);
        }

        List<String> allowed = autorisations.findByOutilId(toolId).stream()
                .filter(Autorisation::isAutorisee)
                .map(Autorisation::getIdentifiantAgent)
                .toList();
        events.publish("TOOL_PERMISSIONS_UPDATED", payload(
                "toolId", toolId, "toolName", outil.getNom(), "allowedAgents", allowed));
        return get(toolId);
    }

    /** Utilisé par M1 : POST /api/tools/authorize. */
    @Transactional(readOnly = true)
    public AuthorizeResponse authorize(AuthorizeRequest request) {
        String agentId = agentValidation.resolveAgentId(request.agentId(), request.agentVersionId());
        Optional<OutilMCP> outil;
        if (request.toolId() != null) {
            outil = outils.findById(request.toolId());
        } else if (request.toolName() != null) {
            outil = outils.findByNom(request.toolName()).stream().findFirst();
        } else {
            throw new ApiException(HttpStatus.BAD_REQUEST, "toolId ou toolName est obligatoire");
        }
        if (outil.isEmpty()) {
            return new AuthorizeResponse(false, "TOOL_NOT_FOUND");
        }
        String reason = evaluate(outil.get(), agentId);
        if (reason != null) {
            publishDenied(outil.get(), agentId, reason);
            return new AuthorizeResponse(false, reason);
        }
        return new AuthorizeResponse(true, "OK");
    }

    /** Renvoie null si l'accès est autorisé, sinon le motif du refus. */
    public String evaluate(OutilMCP outil, String agentId) {
        if (!outil.isActif()) {
            return "TOOL_DISABLED";
        }
        if (outil.getServeur().getEtat() != EtatServeur.ACTIF) {
            return "SERVER_UNAVAILABLE";
        }
        Optional<Autorisation> a = autorisations.findByOutilIdAndIdentifiantAgent(outil.getId(), agentId);
        if (a.isEmpty() || !a.get().isAutorisee()) {
            return "AGENT_NOT_ALLOWED";
        }
        if (a.get().getPolitique() != null && !a.get().getPolitique().isActive()) {
            return "POLICY_INACTIVE";
        }
        return null;
    }

    /** Vrai si l'administrateur a autorisé cet agent pour cet outil (sans tenir compte de l'état de l'outil). */
    @Transactional(readOnly = true)
    public boolean agentAllowed(Long toolId, String agentId) {
        return autorisations.findByOutilIdAndIdentifiantAgent(toolId, agentId)
                .map(a -> a.isAutorisee() && (a.getPolitique() == null || a.getPolitique().isActive()))
                .orElse(false);
    }

    public void publishDenied(OutilMCP outil, String agentId, String reason) {
        events.publish("TOOL_ACCESS_DENIED", payload(
                "toolId", outil.getId(), "toolName", outil.getNom(), "agentId", agentId, "reason", reason));
    }

    private OutilMCP findTool(Long toolId) {
        return outils.findById(toolId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Outil introuvable : " + toolId));
    }
}
