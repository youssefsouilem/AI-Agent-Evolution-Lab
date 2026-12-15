package tn.esprit.evolutionlab.m5.client.dto;

/** Agent reçu de M1 (GET /api/agents). Sert seulement au transfert : rien n'est enregistré dans M5. */
public record AgentDTO(Long id, String name) {}
