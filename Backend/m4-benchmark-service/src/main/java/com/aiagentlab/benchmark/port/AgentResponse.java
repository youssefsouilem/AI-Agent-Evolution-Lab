package com.aiagentlab.benchmark.port;

import java.util.List;

/** Réponse d'un agent : texte produit, durée, tokens consommés et outils réellement appelés. */
public record AgentResponse(String output, long latencyMs, int tokens, List<String> toolCalls) {
}
