package tn.esprit.agentservice.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.esprit.agentservice.entity.AgentProvisioningBatch;

public interface AgentProvisioningBatchRepository extends JpaRepository<AgentProvisioningBatch,String> {}
