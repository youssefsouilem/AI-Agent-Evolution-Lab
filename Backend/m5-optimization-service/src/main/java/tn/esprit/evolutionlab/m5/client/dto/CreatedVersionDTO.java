package tn.esprit.evolutionlab.m5.client.dto;

/** Réponse de M1 après création d'une version : { "id": 4 } (ou "versionId"). */
public record CreatedVersionDTO(Long id, Long versionId) {
    public Long value() { return id != null ? id : versionId; }
}
