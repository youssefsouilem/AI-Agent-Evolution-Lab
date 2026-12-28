package com.esprit.microservice.mcpsecurity.repository;

import com.esprit.microservice.mcpsecurity.entity.Autorisation;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AutorisationRepository extends JpaRepository<Autorisation, Long> {

    List<Autorisation> findByOutilId(Long outilId);

    void deleteByOutilServeurId(Long serveurId);

    boolean existsByPolitiqueId(Long politiqueId);

    Optional<Autorisation> findByOutilIdAndIdentifiantAgent(Long outilId, String identifiantAgent);
}
