package tn.esprit.evolutionlab.m5.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/** Réglages de M5 (préfixe "m5" dans application.properties). */
@ConfigurationProperties(prefix = "m5")
public record M5Properties(
        @DefaultValue("http") String clientsMode,      // "http" (vrais M1/M4 via Feign) ou "fake" (simulés)
        @DefaultValue("") String m1Mode,               // vide = clientsMode ; sinon "http" ou "fake" pour M1 seul
        @DefaultValue("") String m4Mode,               // vide = clientsMode ; sinon "http" ou "fake" pour M4 seul
        @DefaultValue("agent-service") String m1Service,      // nom de M1 dans Eureka
        @DefaultValue("benchmark-service") String m4Service,  // nom de M4 dans Eureka
        @DefaultValue("") String m1Url,                // vide = Eureka ; sinon adresse directe
        @DefaultValue("") String m4Url,
        @DefaultValue("http://localhost:8090") String engineUrl,
        @DefaultValue("") String engineKey,
        @DefaultValue("") String serviceToken,         // jeton de service fixe (facultatif)
        @DefaultValue("") String serviceClientId,      // client Keycloak de M5 (client_credentials), ex. m5-service
        @DefaultValue("") String serviceClientSecret,
        @DefaultValue("") String mlflowUrl,
        @DefaultValue("false") boolean devHeaders,     // true = identité lue dans X-User-Id / X-User-Name / X-User-Role (local seulement)
        @DefaultValue("true") boolean outboxEnabled,
        @DefaultValue("2") int maxConcurrent,
        @DefaultValue("2000") long pollMs,
        @DefaultValue("10") double objectiveWeight,
        @DefaultValue("600") int m4TimeoutSeconds,
        @DefaultValue("1000") long fakeLatencyMs) {

    /** Mode d'un service : sa valeur propre si elle est donnée, sinon clientsMode. */
    public String modeFor(String own) {
        return own == null || own.isBlank() ? clientsMode : own;
    }
}
