package com.esprit.microservice.mcpsecurity.repository;

import com.esprit.microservice.mcpsecurity.entity.PolitiqueAcces;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PolitiqueAccesRepository extends JpaRepository<PolitiqueAcces, Long> {

    java.util.Optional<PolitiqueAcces> findByNomIgnoreCase(String nom);
}
