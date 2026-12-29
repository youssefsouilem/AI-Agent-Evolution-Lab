package com.aiagentlab.benchmark.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * DTO (comme JobDTO dans l'atelier) : sert seulement à recevoir un agent depuis M1.
 * Il n'est PAS enregistré dans la base de M4 : on ne garde que l'identifiant de l'agent.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public class AgentDTO {

    private Long id;
    private String name;
    private String description;
    private String status;

    public AgentDTO() {}

    public AgentDTO(Long id, String name, String description, String status) {
        this.id = id;
        this.name = name;
        this.description = description;
        this.status = status;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
}
