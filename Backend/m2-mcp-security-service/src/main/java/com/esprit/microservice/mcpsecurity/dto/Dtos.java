package com.esprit.microservice.mcpsecurity.dto;

import com.esprit.microservice.mcpsecurity.entity.EtatServeur;
import com.esprit.microservice.mcpsecurity.entity.NiveauRisque;
import com.esprit.microservice.mcpsecurity.entity.OutilMCP;
import com.esprit.microservice.mcpsecurity.entity.TypeTransport;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Map;

/** Contrats JSON de M2 (les noms de champs sont ceux utilisés par le frontend React). */
public final class Dtos {

    private Dtos() {
    }

    public record ServeurRequest(
            @Schema(example = "Données ventes") @NotBlank @Size(max = 255) String nom,
            @Schema(example = "http://localhost:8094") @NotBlank @Size(max = 255) String adresse,
            @Schema(example = "HTTP") @NotNull TypeTransport typeTransport,
            @Schema(description = "Jeton d'accès (facultatif), chiffré en base et jamais renvoyé. "
                    + "En modification : vide = jeton actuel conservé") String secret) {
    }

    public record ServeurResponse(Long id, String nom, String adresse, TypeTransport typeTransport,
                                  EtatServeur etat, long nbOutils, String connecteurId) {
    }

    /** « name » et « inputSchema » répètent « nom » et « schemaEntree » : ce sont les noms lus par M1 (ToolClient). */
    public record OutilResponse(Long id, @Schema(example = "analyser_ventes") String nom, String description,
                                String schemaEntree, boolean actif, NiveauRisque niveauRisque, Long serveurId,
                                String serveurNom,
                                @Schema(description = "Rempli seulement si agentId est donné") Boolean autorisePourAgent,
                                @Schema(description = "= nom (contrat de M1)") String name,
                                @Schema(description = "= schemaEntree (contrat de M1)") String inputSchema) {

        public static OutilResponse of(OutilMCP o, Boolean autorise) {
            return new OutilResponse(o.getId(), o.getNom(), o.getDescription(), o.getSchemaEntree(), o.isActif(),
                    o.getNiveauRisque(), o.getServeur().getId(), o.getServeur().getNom(), autorise,
                    o.getNom(), o.getSchemaEntree());
        }
    }

    public record OutilUpdateRequest(@NotNull Boolean actif) {
    }

    public record PolitiqueRequest(@Schema(example = "Lecture seule") @NotBlank @Size(max = 255) String nom,
                                   @Size(max = 500) String description, Boolean active) {
    }

    public record PolitiqueResponse(Long id, String nom, String description, boolean active) {
    }

    public record AutorisationItem(@Schema(example = "1", description = "Identifiant de l'agent dans M1") @NotBlank String identifiantAgent,
                                   @NotNull Boolean autorisee) {
    }

    public record PermissionsRequest(Long politiqueId, @NotNull @Valid List<AutorisationItem> autorisations) {
    }

    public record PermissionsResponse(Long politiqueId, List<AutorisationItem> autorisations) {
    }

    /** « Cet agent a-t-il le droit d'utiliser cet outil ? » : agentId OU agentVersionId, et toolId OU toolName. */
    public record AuthorizeRequest(@Schema(example = "1") String agentId,
                                   @Schema(description = "Version d'agent M1, utilisée si agentId est absent") Long agentVersionId,
                                   @Schema(example = "1") Long toolId, String toolName) {
    }

    public record AuthorizeResponse(boolean authorized, @Schema(example = "AGENT_NOT_ALLOWED") String reason) {
    }

    /** M1 envoie agentVersionId et arguments ; agentId est accepté pour les tests (Swagger, Postman). */
    public record ExecuteRequest(@Schema(example = "1") String agentId,
                                 @Schema(description = "Version d'agent M1, utilisée si agentId est absent") Long agentVersionId,
                                 @Schema(example = "{\"dataset\": \"ventes-2026\"}") Map<String, Object> arguments) {
    }

    /** Galerie de connecteurs (GitHub, Gmail...) avec leur état de connexion. */
    public record ConnectorResponse(String id, String nom, String categorie, String description,
                                    TypeTransport typeTransport, String adresseModele, boolean authentificationParJeton,
                                    boolean connecte, Long serveurId, EtatServeur etat, long nbOutils) {
    }

    public record ConnectRequest(String adresse, String secret) {
    }

    public record ConnectResponse(ServeurResponse serveur, List<OutilResponse> outils) {
    }

    public record TestResponse(boolean ok, int nbOutils, String message) {
    }

    /** « status » (SUCCESS ou INVALID) et « output » (texte) sont lus par M1 ; « result » est la réponse MCP complète. */
    public record ExecuteResponse(Long toolId, String toolName, @Schema(example = "SUCCESS") String status,
                                  long durationMs, String output, Object result) {
    }
}
