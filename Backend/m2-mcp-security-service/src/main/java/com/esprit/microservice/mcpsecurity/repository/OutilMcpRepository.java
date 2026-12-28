package com.esprit.microservice.mcpsecurity.repository;

import com.esprit.microservice.mcpsecurity.entity.OutilMCP;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OutilMcpRepository extends JpaRepository<OutilMCP, Long> {

    long countByServeurId(Long serveurId);

    List<OutilMCP> findByServeurId(Long serveurId);

    Optional<OutilMCP> findByServeurIdAndNom(Long serveurId, String nom);

    void deleteByServeurId(Long serveurId);

    List<OutilMCP> findByNom(String nom);
}
