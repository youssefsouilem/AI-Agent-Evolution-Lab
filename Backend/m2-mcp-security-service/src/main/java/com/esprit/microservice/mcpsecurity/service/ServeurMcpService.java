package com.esprit.microservice.mcpsecurity.service;

import com.esprit.microservice.mcpsecurity.dto.Dtos.OutilResponse;
import com.esprit.microservice.mcpsecurity.dto.Dtos.ServeurRequest;
import com.esprit.microservice.mcpsecurity.dto.Dtos.ServeurResponse;
import com.esprit.microservice.mcpsecurity.entity.EtatServeur;
import com.esprit.microservice.mcpsecurity.entity.OutilMCP;
import com.esprit.microservice.mcpsecurity.entity.ServeurMCP;
import com.esprit.microservice.mcpsecurity.entity.TypeTransport;
import com.esprit.microservice.mcpsecurity.exception.ApiException;
import com.esprit.microservice.mcpsecurity.repository.AutorisationRepository;
import com.esprit.microservice.mcpsecurity.repository.OutilMcpRepository;
import com.esprit.microservice.mcpsecurity.repository.ServeurMcpRepository;
import com.esprit.microservice.mcpsecurity.util.SecretCipher;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ServeurMcpService {

    private final ServeurMcpRepository serveurs;
    private final OutilMcpRepository outils;
    private final AutorisationRepository autorisations;
    private final McpClient mcpClient;
    private final EventPublisher events;
    private final SecretCipher cipher;

    public ServeurMcpService(ServeurMcpRepository serveurs, OutilMcpRepository outils,
                             AutorisationRepository autorisations, McpClient mcpClient,
                             EventPublisher events, SecretCipher cipher) {
        this.autorisations = autorisations;
        this.serveurs = serveurs;
        this.outils = outils;
        this.mcpClient = mcpClient;
        this.events = events;
        this.cipher = cipher;
    }

    @Transactional(readOnly = true)
    public List<ServeurResponse> list() {
        return serveurs.findAll().stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public ServeurResponse get(Long id) {
        return toResponse(find(id));
    }

    @Transactional
    public ServeurResponse create(ServeurRequest request) {
        validateAddress(request.typeTransport(), request.adresse());
        ServeurMCP s = new ServeurMCP();
        s.setNom(request.nom());
        s.setAdresse(request.adresse());
        s.setTypeTransport(request.typeTransport());
        s.setEtat(EtatServeur.NON_VERIFIE);
        s.setSecretChiffre(cipher.encrypt(request.secret()));
        ServeurMCP saved = serveurs.save(s);

        events.publish("MCP_SERVER_REGISTERED", payload(
                "serverId", saved.getId(), "name", saved.getNom(), "address", saved.getAdresse()));
        return toResponse(saved);
    }

    /** Modifie un serveur. Si l'adresse ou le jeton change, il doit être vérifié de nouveau (Découvrir les outils). */
    @Transactional
    public ServeurResponse update(Long id, ServeurRequest request) {
        validateAddress(request.typeTransport(), request.adresse());
        ServeurMCP s = find(id);
        boolean nouveauSecret = request.secret() != null && !request.secret().isBlank();
        if (nouveauSecret || !s.getAdresse().equals(request.adresse())) {
            s.setEtat(EtatServeur.NON_VERIFIE);
        }
        s.setNom(request.nom());
        s.setAdresse(request.adresse());
        s.setTypeTransport(request.typeTransport());
        if (nouveauSecret) {
            s.setSecretChiffre(cipher.encrypt(request.secret()));
        }
        return toResponse(serveurs.save(s));
    }

    /** Supprime un serveur avec ses outils et leurs autorisations. */
    @Transactional
    public void delete(Long id) {
        ServeurMCP s = find(id);
        autorisations.deleteByOutilServeurId(id);
        autorisations.flush();
        outils.deleteByServeurId(id);
        outils.flush();
        serveurs.delete(s);
        events.publish("MCP_SERVER_DELETED", payload("serverId", id, "name", s.getNom()));
    }

    /** Interroge le serveur MCP (tools/list) et enregistre ou met à jour ses outils. */
    @Transactional(noRollbackFor = ApiException.class)
    public List<OutilResponse> discover(Long serverId) {
        ServeurMCP serveur = find(serverId);

        List<McpClient.ToolDescriptor> found;
        try {
            found = mcpClient.listTools(serveur);
        } catch (ApiException e) {
            serveur.setEtat(EtatServeur.HORS_LIGNE);
            serveurs.save(serveur);
            throw e;
        }

        for (McpClient.ToolDescriptor d : found) {
            OutilMCP outil = outils.findByServeurIdAndNom(serverId, d.name()).orElseGet(() -> {
                OutilMCP o = new OutilMCP();
                o.setServeur(serveur);
                o.setNom(d.name());
                o.setActif(false); // refus par défaut : l'administrateur active l'outil
                return o;
            });
            outil.setDescription(d.description());
            outil.setSchemaEntree(d.inputSchemaJson());
            outil.setNiveauRisque(d.risque());
            outils.save(outil);
        }
        // Un outil que le serveur n'expose plus ne doit pas rester utilisable
        Set<String> noms = found.stream().map(McpClient.ToolDescriptor::name).collect(Collectors.toSet());
        outils.findByServeurId(serverId).stream().filter(o -> !noms.contains(o.getNom())).forEach(o -> {
            o.setActif(false);
            outils.save(o);
        });
        serveur.setEtat(EtatServeur.ACTIF);
        serveurs.save(serveur);

        events.publish("TOOLS_DISCOVERED", payload(
                "serverId", serverId, "serverName", serveur.getNom(), "toolCount", found.size()));

        return outils.findByServeurId(serverId).stream()
                .map(o -> OutilResponse.of(o, null))
                .toList();
    }

    static void validateAddress(TypeTransport transport, String adresse) {
        if (transport != TypeTransport.HTTP) {
            throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "Seul le transport HTTP est géré par M2");
        }
        if (!(adresse.startsWith("http://") || adresse.startsWith("https://"))) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "L'adresse d'un serveur HTTP doit commencer par http:// ou https://");
        }
    }

    private ServeurMCP find(Long id) {
        return serveurs.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Serveur MCP introuvable : " + id));
    }

    ServeurResponse toResponse(ServeurMCP s) {
        return new ServeurResponse(s.getId(), s.getNom(), s.getAdresse(), s.getTypeTransport(), s.getEtat(),
                outils.countByServeurId(s.getId()), s.getConnecteurId());
    }

    static Map<String, Object> payload(Object... keyValues) {
        Map<String, Object> map = new LinkedHashMap<>();
        for (int i = 0; i + 1 < keyValues.length; i += 2) {
            map.put(String.valueOf(keyValues[i]), keyValues[i + 1]);
        }
        return map;
    }
}
