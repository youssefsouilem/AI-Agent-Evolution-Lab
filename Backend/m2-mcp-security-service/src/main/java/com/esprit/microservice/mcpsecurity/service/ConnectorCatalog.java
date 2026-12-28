package com.esprit.microservice.mcpsecurity.service;

import com.esprit.microservice.mcpsecurity.entity.TypeTransport;
import java.util.List;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Galerie des connecteurs proposés à l'administrateur (comme dans Dify).
 * Un modèle ne contient pas d'adresse réelle : l'administrateur renseigne celle de son serveur MCP
 * (sauf pour le serveur de démonstration et GitHub).
 */
@Component
public class ConnectorCatalog {

    public record Modele(String id, String nom, String categorie, String description, TypeTransport transport,
                         String adresseModele, boolean authentificationParJeton) {
    }

    private final List<Modele> modeles;

    public ConnectorCatalog(@Value("${m2.demo-server-url:http://localhost:8094}") String demoUrl) {
        this.modeles = List.of(
            new Modele("demo", "Serveur de démonstration", "Démo",
                    "Outils de test pour la soutenance (serveur MCP local).", TypeTransport.HTTP, demoUrl, false),
            new Modele("github", "GitHub", "Développement",
                    "Dépôts, issues et pull requests.", TypeTransport.HTTP, "https://api.githubcopilot.com/mcp/", true),
            new Modele("gmail", "Gmail", "Communication",
                    "Lire et envoyer des e-mails.", TypeTransport.HTTP, "", true),
            new Modele("google-drive", "Google Drive", "Productivité",
                    "Fichiers et documents partagés.", TypeTransport.HTTP, "", true),
            new Modele("google-calendar", "Google Agenda", "Productivité",
                    "Événements et rendez-vous.", TypeTransport.HTTP, "", true),
            new Modele("slack", "Slack", "Communication",
                    "Messages et canaux d’équipe.", TypeTransport.HTTP, "", true),
            new Modele("notion", "Notion", "Productivité",
                    "Pages et bases de notes.", TypeTransport.HTTP, "", true),
            new Modele("postgresql", "PostgreSQL", "Données",
                    "Interroger une base SQL.", TypeTransport.HTTP, "", true),
            new Modele("fichiers-locaux", "Fichiers locaux", "Données",
                    "Lire des fichiers importés.", TypeTransport.HTTP, "", false));
    }

    public List<Modele> all() {
        return modeles;
    }

    public Optional<Modele> find(String id) {
        return modeles.stream().filter(m -> m.id().equals(id)).findFirst();
    }
}
