package tn.esprit.mission.service;

import com.fasterxml.jackson.databind.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import feign.FeignException;
import tn.esprit.mission.client.M1ProvisioningApi;
import org.springframework.web.server.ResponseStatusException;

@Component
public class M1ProvisioningClient {
    private final M1ProvisioningApi client;
    private final boolean development;
    private final boolean security;
    private final String devUser;
    private final ObjectMapper mapper;
    public M1ProvisioningClient(M1ProvisioningApi client,ObjectMapper mapper,
        @Value("${m1.provisioning.dev-identity-enabled:false}") boolean development,
        @Value("${security.enabled:false}") boolean security,
        @Value("${m1.provisioning.dev-user:dev-user}") String devUser) {
        this.client=client;this.mapper=mapper;this.development=development;this.security=security;this.devUser=devUser;
    }
    public String callerKey() {
        var auth=SecurityContextHolder.getContext().getAuthentication();
        if(auth instanceof JwtAuthenticationToken jwt) return jwt.getToken().getSubject();
        if(development && !security) return devUser;
        throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,"Connectez-vous pour créer des agents dans M1.");
    }
    public JsonNode provision(JsonNode request) {
        try {
            callerKey();
            var auth=SecurityContextHolder.getContext().getAuthentication();
            boolean jwt=auth instanceof JwtAuthenticationToken;
            var result=client.provision(request,
                jwt ? "Bearer " + ((JwtAuthenticationToken)auth).getToken().getTokenValue() : null,
                jwt ? null : devUser, jwt ? null : "USER");
            if(result==null || !result.isObject()) throw new IllegalArgumentException("Réponse de création M1 invalide.");
            return result;
        } catch(FeignException error) {
            String reason="M1 ne peut pas créer ces agents. Vérifiez les autorisations et les modèles configurés.";
            try {
                if("AGENT_QUOTA_EXCEEDED".equals(mapper.readTree(error.contentUTF8()).path("errorCode").asText()))
                    reason="Quota M1 insuffisant pour créer les agents proposés. Demandez une augmentation du quota à l’administrateur.";
            } catch(Exception ignored) { }
            if (error.status() > 0) throw new ResponseStatusException(HttpStatus.valueOf(error.status()),reason);
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,"M1 est indisponible. Réessayez la même confirmation : elle ne créera pas de doublons.");

        }
    }
}
