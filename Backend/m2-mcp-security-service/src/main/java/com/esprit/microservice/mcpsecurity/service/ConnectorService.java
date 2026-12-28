package com.esprit.microservice.mcpsecurity.service;

import static com.esprit.microservice.mcpsecurity.service.ServeurMcpService.payload;

import com.esprit.microservice.mcpsecurity.dto.Dtos.ConnectRequest;
import com.esprit.microservice.mcpsecurity.dto.Dtos.ConnectResponse;
import com.esprit.microservice.mcpsecurity.dto.Dtos.ConnectorResponse;
import com.esprit.microservice.mcpsecurity.dto.Dtos.OutilResponse;
import com.esprit.microservice.mcpsecurity.dto.Dtos.TestResponse;
import com.esprit.microservice.mcpsecurity.entity.EtatServeur;
import com.esprit.microservice.mcpsecurity.entity.ServeurMCP;
import com.esprit.microservice.mcpsecurity.exception.ApiException;
import com.esprit.microservice.mcpsecurity.repository.OutilMcpRepository;
import com.esprit.microservice.mcpsecurity.repository.ServeurMcpRepository;
import com.esprit.microservice.mcpsecurity.util.SecretCipher;
import java.util.List;
import java.util.Optional;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

/** Galerie de connecteurs : lister, tester une connexion, connecter puis découvrir les outils. */
@Service
public class ConnectorService {

    private final ConnectorCatalog catalog;
    private final ServeurMcpRepository serveurs;
    private final OutilMcpRepository outils;
    private final ServeurMcpService serveurService;
    private final McpClient mcpClient;
    private final EventPublisher events;
    private final SecretCipher cipher;

    public ConnectorService(ConnectorCatalog catalog, ServeurMcpRepository serveurs, OutilMcpRepository outils,
                            ServeurMcpService serveurService, McpClient mcpClient, EventPublisher events,
                            SecretCipher cipher) {
        this.catalog = catalog;
        this.serveurs = serveurs;
        this.outils = outils;
        this.serveurService = serveurService;
        this.mcpClient = mcpClient;
        this.events = events;
        this.cipher = cipher;
    }

    public List<ConnectorResponse> list() {
        return catalog.all().stream().map(m -> {
            Optional<ServeurMCP> s = serveurs.findByConnecteurId(m.id());
            return new ConnectorResponse(m.id(), m.nom(), m.categorie(), m.description(), m.transport(),
                    m.adresseModele(), m.authentificationParJeton(), s.isPresent(),
                    s.map(ServeurMCP::getId).orElse(null), s.map(ServeurMCP::getEtat).orElse(null),
                    s.map(x -> outils.countByServeurId(x.getId())).orElse(0L));
        }).toList();
    }

    /** « Tester la connexion » : contacte le serveur sans rien enregistrer. */
    public TestResponse test(String connectorId, ConnectRequest request) {
        ConnectorCatalog.Modele modele = modele(connectorId);
        String adresse = resolveAddress(modele, request);
        ServeurMCP transitoire = new ServeurMCP();
        transitoire.setNom(modele.nom());
        transitoire.setAdresse(adresse);
        transitoire.setTypeTransport(modele.transport());
        try {
            int n = mcpClient.listTools(transitoire, request.secret()).size();
            return new TestResponse(true, n, "Connexion réussie : " + n + " outil(s) trouvé(s).");
        } catch (ApiException e) {
            return new TestResponse(false, 0, e.getMessage());
        }
    }

    /** « Connecter et découvrir » : enregistre le serveur (jeton chiffré) puis découvre ses outils. */
    public ConnectResponse connect(String connectorId, ConnectRequest request) {
        ConnectorCatalog.Modele modele = modele(connectorId);
        String adresse = resolveAddress(modele, request);

        Optional<ServeurMCP> existing = serveurs.findByConnecteurId(connectorId);
        boolean created = existing.isEmpty();
        ServeurMCP s = existing.orElseGet(ServeurMCP::new);
        s.setNom(modele.nom());
        s.setAdresse(adresse);
        s.setTypeTransport(modele.transport());
        s.setConnecteurId(connectorId);
        s.setEtat(EtatServeur.NON_VERIFIE);
        if (request.secret() != null && !request.secret().isBlank()) {
            s.setSecretChiffre(cipher.encrypt(request.secret()));
        }
        ServeurMCP saved = serveurs.save(s);

        if (created) {
            events.publish("MCP_SERVER_REGISTERED", payload(
                    "serverId", saved.getId(), "name", saved.getNom(), "address", saved.getAdresse()));
        }
        List<OutilResponse> tools = serveurService.discover(saved.getId()); // 502 si injoignable (serveur marqué HORS_LIGNE)
        return new ConnectResponse(serveurService.get(saved.getId()), tools);
    }

    private ConnectorCatalog.Modele modele(String id) {
        return catalog.find(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Connecteur inconnu : " + id));
    }

    private String resolveAddress(ConnectorCatalog.Modele modele, ConnectRequest request) {
        String adresse = request.adresse() != null && !request.adresse().isBlank() ? request.adresse() : modele.adresseModele();
        if (adresse == null || adresse.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "L'adresse du serveur MCP est obligatoire pour « " + modele.nom() + " »");
        }
        ServeurMcpService.validateAddress(modele.transport(), adresse);
        return adresse;
    }
}
