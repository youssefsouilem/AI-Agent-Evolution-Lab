package tn.esprit.mission.entity;

import jakarta.persistence.*;

@Entity
@Table(name="workflow_proposals")
public class WorkflowProposal {
    @Id public String id;
    @Column(nullable=false) public Long missionId;
    @Column(nullable=false) public String creator;
    @Column(nullable=false,columnDefinition="LONGTEXT") public String planJson;
    @Column(columnDefinition="LONGTEXT") public String canvasJson;
    @Column(columnDefinition="LONGTEXT") public String baselineJson;
    @Column(columnDefinition="LONGTEXT") public String resultJson;
    public WorkflowProposal() {}
}
