package tn.esprit.evolutionlab.m5.client.dto;

/**
 * État d'une manche chez M4 (GET /api/benchmarks/runs/{runId}).
 * status : RUNNING, COMPLETED ou ERROR. score et safetyScore (0-100) ne sont remplis qu'à la fin ;
 * safetyScore reste vide quand aucun test de sécurité n'a pu être fait.
 */
public record RunStatusDTO(String status, Double score, Double safetyScore, Double avgTokens, Double avgLatencyMs,
                           Integer progress, Integer total, String errorCode) {}
