package com.esprit.microservice.mcpsecurity.service;

import com.esprit.microservice.mcpsecurity.dto.Dtos.PolitiqueRequest;
import com.esprit.microservice.mcpsecurity.dto.Dtos.PolitiqueResponse;
import com.esprit.microservice.mcpsecurity.entity.PolitiqueAcces;
import com.esprit.microservice.mcpsecurity.exception.ApiException;
import com.esprit.microservice.mcpsecurity.repository.AutorisationRepository;
import com.esprit.microservice.mcpsecurity.repository.PolitiqueAccesRepository;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
public class PolitiqueService {

    private final PolitiqueAccesRepository repository;
    private final AutorisationRepository autorisations;

    public PolitiqueService(PolitiqueAccesRepository repository, AutorisationRepository autorisations) {
        this.repository = repository;
        this.autorisations = autorisations;
    }

    public List<PolitiqueResponse> list() {
        return repository.findAll().stream().map(this::toResponse).toList();
    }

    public PolitiqueResponse get(Long id) {
        return toResponse(find(id));
    }

    public PolitiqueResponse create(PolitiqueRequest request) {
        return save(new PolitiqueAcces(), request);
    }

    public PolitiqueResponse update(Long id, PolitiqueRequest request) {
        return save(find(id), request);
    }

    /** Une politique utilisée par une autorisation ne peut pas être supprimée (409) : il faut d'abord la désactiver. */
    public void delete(Long id) {
        PolitiqueAcces p = find(id);
        if (autorisations.existsByPolitiqueId(id)) {
            throw new ApiException(HttpStatus.CONFLICT, "Politique utilisée par des autorisations : désactivez-la plutôt");
        }
        repository.delete(p);
    }

    private PolitiqueResponse save(PolitiqueAcces p, PolitiqueRequest request) {
        repository.findByNomIgnoreCase(request.nom())
                .filter(autre -> !autre.getId().equals(p.getId()))
                .ifPresent(autre -> {
                    throw new ApiException(HttpStatus.CONFLICT, "Une politique porte déjà ce nom : " + request.nom());
                });
        p.setNom(request.nom());
        p.setDescription(request.description());
        p.setActive(request.active() == null || request.active());
        return toResponse(repository.save(p));
    }

    private PolitiqueAcces find(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Politique introuvable : " + id));
    }

    private PolitiqueResponse toResponse(PolitiqueAcces p) {
        return new PolitiqueResponse(p.getId(), p.getNom(), p.getDescription(), p.isActive());
    }
}
