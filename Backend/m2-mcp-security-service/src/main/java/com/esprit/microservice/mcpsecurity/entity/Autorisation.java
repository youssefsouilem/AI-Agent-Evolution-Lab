package com.esprit.microservice.mcpsecurity.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "autorisation", uniqueConstraints = @UniqueConstraint(columnNames = {"outil_id", "identifiantAgent"}))
public class Autorisation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "outil_id")
    private OutilMCP outil;

    @ManyToOne
    @JoinColumn(name = "politique_id")
    private PolitiqueAcces politique;

    /** Identifiant de l'agent : l'agent appartient à M1, aucune jointure SQL entre services. */
    @Column(nullable = false)
    private String identifiantAgent;

    @Column(nullable = false)
    private boolean autorisee;

    private LocalDateTime dateCreation = LocalDateTime.now();

    public Long getId() { return id; }
    public OutilMCP getOutil() { return outil; }
    public void setOutil(OutilMCP outil) { this.outil = outil; }
    public PolitiqueAcces getPolitique() { return politique; }
    public void setPolitique(PolitiqueAcces politique) { this.politique = politique; }
    public String getIdentifiantAgent() { return identifiantAgent; }
    public void setIdentifiantAgent(String identifiantAgent) { this.identifiantAgent = identifiantAgent; }
    public boolean isAutorisee() { return autorisee; }
    public void setAutorisee(boolean autorisee) { this.autorisee = autorisee; }
    public LocalDateTime getDateCreation() { return dateCreation; }
}
