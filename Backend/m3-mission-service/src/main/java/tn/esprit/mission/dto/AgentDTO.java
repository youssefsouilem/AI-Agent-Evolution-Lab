package tn.esprit.mission.dto;

import java.util.List;

public class AgentDTO {
    private Long id;
    private String name;
    private String description;
    private String status;
    private List<AgentVersionResponse> versions;

    public AgentDTO() {}

    public AgentDTO(Long id, String name, String description, String status,
            List<AgentVersionResponse> versions) {
        this.id = id;
        this.name = name;
        this.description = description;
        this.status = status;
        this.versions = versions;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public List<AgentVersionResponse> getVersions() { return versions; }
    public void setVersions(List<AgentVersionResponse> versions) { this.versions = versions; }
}
