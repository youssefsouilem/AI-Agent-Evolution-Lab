package com.esprit.microservice.mcpsecurity.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "outil_mcp", uniqueConstraints = @UniqueConstraint(columnNames = {"serveur_id", "nom"}))
public class OutilMCP {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String nom;

    @Column(length = 1000)
    private String description;

    @Column(columnDefinition = "TEXT")
    private String schemaEntree;

    /** Un outil découvert est désactivé par défaut : l'administrateur doit l'activer. */
    @Column(nullable = false)
    private boolean actif = false;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private NiveauRisque niveauRisque = NiveauRisque.LECTURE;

    @ManyToOne(optional = false)
    @JoinColumn(name = "serveur_id")
    private ServeurMCP serveur;

    public NiveauRisque getNiveauRisque() { return niveauRisque; }
    public void setNiveauRisque(NiveauRisque niveauRisque) { this.niveauRisque = niveauRisque; }
    public Long getId() { return id; }
    public String getNom() { return nom; }
    public void setNom(String nom) { this.nom = nom; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getSchemaEntree() { return schemaEntree; }
    public void setSchemaEntree(String schemaEntree) { this.schemaEntree = schemaEntree; }
    public boolean isActif() { return actif; }
    public void setActif(boolean actif) { this.actif = actif; }
    public ServeurMCP getServeur() { return serveur; }
    public void setServeur(ServeurMCP serveur) { this.serveur = serveur; }
}
