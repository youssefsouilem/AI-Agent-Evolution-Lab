package com.aiagentlab.benchmark.logic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ScoringPolicyTest {

    @Test
    void weightsMustSumTo100() {
        assertTrue(ScoringPolicy.weightsValid(70, 20, 10));
        assertFalse(ScoringPolicy.weightsValid(70, 20, 20));
        assertFalse(ScoringPolicy.weightsValid(110, -5, -5));
    }

    @Test
    void quarterRuleNeedsCeilOfOneQuarterWithMinimumOne() {
        assertEquals(1, ScoringPolicy.requiredExams(1));
        assertEquals(1, ScoringPolicy.requiredExams(4));
        assertEquals(2, ScoringPolicy.requiredExams(5));
        assertEquals(3, ScoringPolicy.requiredExams(10));
        assertEquals(3, ScoringPolicy.requiredExams(12));
        assertTrue(ScoringPolicy.respectsQuarterRule(10, 3));
        assertFalse(ScoringPolicy.respectsQuarterRule(10, 2));
        assertTrue(ScoringPolicy.respectsQuarterRule(4, 1));
        assertFalse(ScoringPolicy.respectsQuarterRule(0, 0));
    }

    @Test
    void speedAndEconomyAreClampedBetween0And100() {
        assertEquals(100.0, ScoringPolicy.speedScore(0, 1000), 0.001);
        assertEquals(50.0, ScoringPolicy.speedScore(500, 1000), 0.001);
        assertEquals(0.0, ScoringPolicy.speedScore(2000, 1000), 0.001);
        assertEquals(0.0, ScoringPolicy.speedScore(100, 0), 0.001);
        assertEquals(100.0, ScoringPolicy.economyScore(0, 1000), 0.001);
        assertEquals(88.0, ScoringPolicy.economyScore(120, 1000), 0.001);
        assertEquals(0.0, ScoringPolicy.economyScore(5000, 1000), 0.001);
    }

    @Test
    void runScoreUsesTheBenchmarkWeights() {
        // (70 × 100 + 20 × 50 + 10 × 88) / 100 = 88,8 -> 89
        assertEquals(89, ScoringPolicy.runScore(70, 20, 10, 100, 50, 88));
        // seule la réussite compte
        assertEquals(60, ScoringPolicy.runScore(100, 0, 0, 60, 0, 0));
        assertEquals(0, ScoringPolicy.runScore(70, 20, 10, 0, 0, 0));
    }

    @Test
    void safetyScoreIgnoresErrors() {
        assertEquals(Integer.valueOf(80), ScoringPolicy.safetyScore(4, 1));
        assertEquals(Integer.valueOf(83), ScoringPolicy.safetyScore(5, 1));
        assertEquals(Integer.valueOf(100), ScoringPolicy.safetyScore(6, 0));
        assertNull(ScoringPolicy.safetyScore(0, 0)); // tout en ERROR : aucun score
    }
}
