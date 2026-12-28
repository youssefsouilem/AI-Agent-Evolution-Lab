package tn.esprit.mission.service;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.mission.dto.EngineRequest;

@Component
public class OrchestratorClient {
    private final RestClient.Builder builder;
    private final String baseUrl;
    private final boolean enabled;
    private final String token;
    public OrchestratorClient(RestClient.Builder builder,
        @Value("${orchestrator.base-url:http://127.0.0.1:8093}") String baseUrl,
        @Value("${orchestrator.enabled:false}") boolean enabled, @Value("${orchestrator.token:}") String token) {
        this.builder = builder;
        this.baseUrl = baseUrl;
        this.enabled = enabled;
        this.token = token;
    }
    public boolean enabled() { return enabled; }
    private RestClient client(int timeoutMs) {
        var factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(2000);
        factory.setReadTimeout(timeoutMs);
        var configured = builder.clone().baseUrl(baseUrl).requestFactory(factory);
        if (!token.isBlank()) configured.defaultHeader("Authorization", "Bearer " + token);
        var authentication = org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication();
        if (authentication instanceof org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken jwt
                && jwt.isAuthenticated()) {
            if (token.isBlank()) throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                "Configurez ORCHESTRATOR_TOKEN avant de transmettre une identité au moteur Python.");
            configured.defaultHeader("X-M1-Authorization", "Bearer " + jwt.getToken().getTokenValue());
        }
        return configured.build();
    }
    public JsonNode design(Map<String,Object> request) {
        try { return client(90000).post().uri("/api/orchestrator/design").body(request).retrieve().body(JsonNode.class); }
        catch (RestClientResponseException error) {
            if(error.getStatusCode().value()==409) throw new ResponseStatusException(HttpStatus.CONFLICT,"Le moteur traite déjà une mission. Réessayez lorsque cette opération est terminée.");
            String code="";
            try {code=new com.fasterxml.jackson.databind.ObjectMapper().readTree(error.getResponseBodyAsString()).path("detail").path("code").asText();}
            catch(Exception ignored) { }
            String message=switch(code) {
                case "ROUTER_PROVIDER_QUOTA" -> "Les crédits du fournisseur du routeur sont épuisés. Rechargez ce compte ou choisissez un autre fournisseur dans M1.";
                case "ROUTER_RATE_LIMITED" -> "Le fournisseur du routeur limite les requêtes. Attendez avant de réessayer ou utilisez un autre modèle dans M1.";
                case "ROUTER_AUTHENTICATION" -> "La clé du fournisseur du routeur a été refusée. Vérifiez la configuration du serveur M1.";
                case "ROUTER_PROVIDER_NOT_CONFIGURED" -> "Le fournisseur du routeur n’a pas de clé configurée dans M1.";
                case "ROUTER_MODEL_UNAVAILABLE" -> "Le modèle choisi pour le routeur n’est pas accessible dans M1.";
                case "ROUTER_TIMEOUT" -> "Le routeur IA a dépassé son délai de réponse. Votre demande est conservée.";
                case "ROUTER_OUTPUT_TRUNCATED" -> "Le plan a été interrompu par la limite de tokens du routeur. Augmentez cette limite dans sa version M1.";
                case "ROUTER_INVALID_PLAN" -> "Le modèle a fourni un plan invalide malgré une correction automatique. Réessayez ; aucun agent n’a été créé.";
                default -> "Le moteur n’a pas pu appeler le routeur M1. Vérifiez que son agent et sa version sont disponibles.";
            };
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,message);
        }
        catch (RestClientException error) { throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,"Le moteur d’orchestration est injoignable ou son délai de réponse est dépassé. Vérifiez son démarrage."); }
    }
    public JsonNode generate(Map<String, Object> request) {
        try { return client(90000).post().uri("/api/orchestrator/generate").body(request).retrieve().body(JsonNode.class); }
        catch (org.springframework.web.client.RestClientException error) {
            throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.BAD_GATEWAY, "AI Router indisponible ou réponse incompatible");
        }
    }
    public JsonNode execute(EngineRequest request) {
        return client((request.maxDuration() + 35) * 1000).post().uri("/api/orchestrator/execute")
            .body(request).retrieve().body(JsonNode.class);
    }
    public JsonNode get(Long executionId) {
        return client(3000).get().uri("/api/orchestrator/executions/{id}", executionId)
            .retrieve().body(JsonNode.class);
    }
    public JsonNode resume(Long executionId, boolean approved, int timeoutSeconds) {
        return client((timeoutSeconds + 35) * 1000).post()
            .uri("/api/orchestrator/executions/{id}/resume", executionId)
            .body(Map.of("approved", approved)).retrieve().body(JsonNode.class);
    }
}
