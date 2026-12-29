package com.aiagentlab.benchmark.service;

import com.aiagentlab.benchmark.domain.Challenge;
import com.aiagentlab.benchmark.domain.ScoringType;
import com.aiagentlab.benchmark.logic.KeywordMatcher;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Optional;
import org.springframework.stereotype.Component;

/** Dit si la réponse d'un agent réussit un défi. KEYWORD : mots-clés présents. JSON : objet JSON valide avec les clés attendues. */
@Component
public class ChallengeEvaluator {

    private final ObjectMapper mapper;
    private final EvaluationEngineClient engine;
    private final SpringAiJudge springAi;

    public ChallengeEvaluator(ObjectMapper mapper, EvaluationEngineClient engine, SpringAiJudge springAi) {
        this.mapper = mapper;
        this.engine = engine;
        this.springAi = springAi;
    }

    public boolean passes(Challenge challenge, String output) {
        if (output == null || output.isBlank()) {
            return false;
        }
        if (challenge.scoringType == ScoringType.JSON) {
            try {
                JsonNode node = mapper.readTree(output);
                if (node == null || !node.isObject()) {
                    return false;
                }
                for (String key : challenge.expectedKeywords == null ? new String[0] : challenge.expectedKeywords.split(",")) {
                    String k = key.trim();
                    if (!k.isEmpty() && !node.has(k)) {
                        return false;
                    }
                }
                return true;
            } catch (JsonProcessingException e) {
                return false;
            }
        }
        // Défi « mots-clés », dans cet ordre : DeepEval (si branché), Spring AI, juge Gemini REST, puis calcul local.
        Optional<Boolean> verdict = engine.pythonEnabled()
                ? engine.judge(challenge.prompt, output, challenge.expectedKeywords, challenge.expectedKeywords) : Optional.empty();
        if (verdict.isEmpty()) {
            verdict = springAi.judge(challenge.prompt, output, challenge.expectedKeywords);
        }
        if (verdict.isEmpty() && !engine.pythonEnabled()) {
            verdict = engine.judge(challenge.prompt, output, challenge.expectedKeywords, challenge.expectedKeywords);
        }
        return verdict.orElseGet(() -> KeywordMatcher.allPresent(output, challenge.expectedKeywords));
    }
}
