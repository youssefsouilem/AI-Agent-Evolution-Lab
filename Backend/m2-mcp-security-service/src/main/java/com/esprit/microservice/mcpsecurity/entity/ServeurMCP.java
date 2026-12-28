package com.esprit.microservice.mcpsecurity.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "serveur_mcp")
public class ServeurMCP {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String nom;

    @Column(nullable = false)
    private String adresse;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TypeTransport typeTransport;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private EtatServeur etat = EtatServeur.NON_VERIFIE;

    /** Identifiant du modèle de connecteur (github, gmail...) ; null pour un serveur personnalisé. */
    private String connecteurId;

    /** Jeton d'accès chiffré (AES-GCM). Jamais renvoyé par l'API. */
    @Column(length = 1000)
    private String secretChiffre;

    public String getConnecteurId() { return connecteurId; }
    public void setConnecteurId(String connecteurId) { this.connecteurId = connecteurId; }
    public String getSecretChiffre() { return secretChiffre; }
    public void setSecretChiffre(String secretChiffre) { this.secretChiffre = secretChiffre; }

    public Long getId() { return id; }
    public String getNom() { return nom; }
    public void setNom(String nom) { this.nom = nom; }
    public String getAdresse() { return adresse; }
    public void setAdresse(String adresse) { this.adresse = adresse; }
    public TypeTransport getTypeTransport() { return typeTransport; }
    public void setTypeTransport(TypeTransport typeTransport) { this.typeTransport = typeTransport; }
    public EtatServeur getEtat() { return etat; }
    public void setEtat(EtatServeur etat) { this.etat = etat; }
}
