package com.esprit.microservice.mcpsecurity.repository;

import com.esprit.microservice.mcpsecurity.entity.ServeurMCP;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ServeurMcpRepository extends JpaRepository<ServeurMCP, Long> {

    java.util.Optional<ServeurMCP> findByConnecteurId(String connecteurId);
}
