package tn.esprit.agentservice.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name="agent_provisioning_batches")
@Getter @Setter
public class AgentProvisioningBatch {
    @Id @Column(length=500) private String id;
    @Column(nullable=false,length=64) private String requestHash;
    @Column(nullable=false,columnDefinition="CLOB") private String responseJson;
}
