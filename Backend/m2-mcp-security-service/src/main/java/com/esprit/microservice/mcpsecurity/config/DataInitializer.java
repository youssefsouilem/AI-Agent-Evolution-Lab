package com.esprit.microservice.mcpsecurity.config;

import com.esprit.microservice.mcpsecurity.entity.PolitiqueAcces;
import com.esprit.microservice.mcpsecurity.repository.PolitiqueAccesRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class DataInitializer {

    /** Crée les politiques d'accès par défaut au premier démarrage. */
    @Bean
    CommandLineRunner initPolicies(PolitiqueAccesRepository repository) {
        return args -> {
            if (repository.count() == 0) {
                create(repository, "Lecture seule", "L'agent peut seulement consulter des données.");
                create(repository, "Lecture et écriture", "L'agent peut consulter et modifier des données.");
                create(repository, "Accès restreint", "Usage limité et surveillé.");
            }
        };
    }

    private void create(PolitiqueAccesRepository repository, String nom, String description) {
        PolitiqueAcces p = new PolitiqueAcces();
        p.setNom(nom);
        p.setDescription(description);
        p.setActive(true);
        repository.save(p);
    }
}
