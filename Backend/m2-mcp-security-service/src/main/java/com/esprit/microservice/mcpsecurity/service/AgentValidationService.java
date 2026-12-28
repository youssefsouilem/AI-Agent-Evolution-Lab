package com.esprit.microservice.mcpsecurity.service;

import com.esprit.microservice.mcpsecurity.client.AgentClient;
import com.esprit.microservice.mcpsecurity.exception.ApiException;
import feign.FeignException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

/**
 * Tout ce que M2 demande à M1 (OpenFeign) à propos des agents.
 * - Donner un droit : l'agent doit exister ; si M1 est arrêté, le contrôle est ignoré (avertissement).
 * - Exécuter un outil : l'agent doit appartenir à l'utilisateur ; si M1 est arrêté, l'exécution est refusée (503).
 */
@Service
public class AgentValidationService {

    private static final Logger log = LoggerFactory.getLogger(AgentValidationService.class);

    private final AgentClient agentClient;
    private final boolean enabled;
    /** Une version appartient toujours au même agent : on peut garder la réponse de M1. */
    private final Map<Long, Long> agentParVersion = new ConcurrentHashMap<>();

    public AgentValidationService(AgentClient agentClient, @Value("${m2.agents.validate:true}") boolean enabled) {
        this.agentClient = agentClient;
        this.enabled = enabled;
    }

    /** Avant d'accorder un droit : l'agent existe-t-il dans M1 ? */
    public void ensureExists(String agentId) {
        long id = parse(agentId);
        if (!enabled) {
            return;
        }
        try {
            agentClient.getAgent(id);
        } catch (FeignException.NotFound e) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Agent introuvable dans M1 : " + agentId);
        } catch (Exception e) {
            log.warn("M1 indisponible : contrôle de l'agent {} ignoré ({})", agentId, e.getMessage());
        }
    }

    /** Avant d'exécuter un outil : l'agent appartient-il à l'utilisateur du jeton ? M1 répond 404 sinon. */
    public void ensureUsableByCaller(String agentId) {
        long id = parse(agentId);
        if (!enabled) {
            return;
        }
        try {
            agentClient.getAgent(id);
        } catch (FeignException.NotFound | FeignException.Forbidden e) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Cet agent n'existe pas ou ne vous appartient pas : " + agentId);
        } catch (Exception e) {
            throw m1Indisponible(e);
        }
    }

    /** M1 envoie agentVersionId, les droits de M2 portent sur l'agent : on retrouve l'agent de cette version. */
    public String resolveAgentId(String agentId, Long agentVersionId) {
        if (agentId != null && !agentId.isBlank()) {
            return agentId;
        }
        if (agentVersionId == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "agentId ou agentVersionId est obligatoire");
        }
        Long connu = agentParVersion.get(agentVersionId);
        if (connu != null) {
            return String.valueOf(connu);
        }
        try {
            for (AgentClient.AgentDto agent : agentClient.listAgents(true)) {
                agentClient.listVersions(agent.id()).forEach(v -> agentParVersion.put(v.id(), agent.id()));
                if (agentParVersion.containsKey(agentVersionId)) {
                    return String.valueOf(agent.id());
                }
            }
        } catch (Exception e) {
            throw m1Indisponible(e);
        }
        throw new ApiException(HttpStatus.FORBIDDEN, "Version d'agent inconnue ou qui ne vous appartient pas : " + agentVersionId);
    }

    private ApiException m1Indisponible(Exception e) {
        log.warn("Appel de M1 impossible : {}", e.getMessage());
        return new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "Le service des agents (M1) ne répond pas. Réessayez plus tard.");
    }

    private long parse(String agentId) {
        try {
            return Long.parseLong(agentId);
        } catch (NumberFormatException e) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Identifiant d'agent invalide : " + agentId);
        }
    }
}
