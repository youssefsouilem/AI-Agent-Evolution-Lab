package tn.esprit.evolutionlab.m5.security;

import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Garde en mémoire le jeton Keycloak de l'utilisateur qui a lancé chaque étude.
 * Les tests faits en arrière-plan (M4, qui appelle M1) utilisent ce jeton : M1 n'accepte
 * d'exécuter un agent que pour son propriétaire.
 * La durée de vie du jeton est réglée dans Keycloak (Realm settings > Tokens > Access Token Lifespan).
 */
@Component
public class StudyTokens {
    private final Map<Long, String> byStudy = new ConcurrentHashMap<>();

    public void remember(long studyId, String bearer) {
        if (bearer != null) byStudy.put(studyId, bearer);
    }

    public String get(long studyId) {
        return byStudy.get(studyId);
    }
}
