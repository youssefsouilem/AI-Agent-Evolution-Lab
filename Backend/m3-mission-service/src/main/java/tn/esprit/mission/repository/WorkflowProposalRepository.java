package tn.esprit.mission.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.esprit.mission.entity.WorkflowProposal;

public interface WorkflowProposalRepository extends JpaRepository<WorkflowProposal,String> {}
