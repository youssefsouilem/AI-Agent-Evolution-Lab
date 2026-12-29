package tn.esprit.evolutionlab.m5.client.dto;

/** Version d'un agent reçue de M1 (GET /api/agents/{id}/versions). */
public record VersionDTO(Long id, String label) {}
