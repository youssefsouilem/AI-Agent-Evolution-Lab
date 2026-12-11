package com.aiagentlab.benchmark.logic;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class SimulationHintsTest {

    @Test
    void keywordChallengesGetTheKeywords() {
        assertEquals("fermer with", SimulationHints.forChallenge("KEYWORD", "fermer, with"));
    }

    @Test
    void jsonChallengesGetAnObjectWithTheExpectedKeys() {
        assertEquals("{\"nom\":\"valeur\",\"total\":\"valeur\"}", SimulationHints.forChallenge("JSON", "nom, total"));
        assertEquals("{}", SimulationHints.forChallenge("JSON", ""));
    }
}
