package com.aiagentlab.benchmark.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * DTO : une version d'un agent de M1 (reçue par Feign, jamais enregistrée dans la base de M4).
 * Sert à afficher « Nom de l'agent + numéro de version » et à lancer une manche sur la bonne version.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public class AgentVersionDTO {

    private Long id;
    private Long agentId;
    private int versionNumber;
    private String provider;
    private String model;
    private String label;
    private boolean active;

    public AgentVersionDTO() {}

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getAgentId() { return agentId; }
    public void setAgentId(Long agentId) { this.agentId = agentId; }
    public int getVersionNumber() { return versionNumber; }
    public void setVersionNumber(int versionNumber) { this.versionNumber = versionNumber; }
    public String getProvider() { return provider; }
    public void setProvider(String provider) { this.provider = provider; }
    public String getModel() { return model; }
    public void setModel(String model) { this.model = model; }
    public String getLabel() { return label; }
    public void setLabel(String label) { this.label = label; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
}
