package com.aiagentlab.benchmark.logic;

/**
 * Règles de calcul de M4 (logique pure, sans Spring).
 * Score d'une manche = (poidsRéussite × réussite + poidsRapidité × rapidité + poidsÉconomie × économie) / 100
 */
public final class ScoringPolicy {

    public static final int DEFAULT_TOKENS_BUDGET = 1000;

    private ScoringPolicy() {
    }

    /** Les trois poids doivent être positifs ou nuls et faire 100 au total. */
    public static boolean weightsValid(int success, int latency, int cost) {
        return success >= 0 && latency >= 0 && cost >= 0 && success + latency + cost == 100;
    }

    /** Rapidité sur 100 : 100 si la réponse est immédiate, 0 si elle atteint le délai maximum. */
    public static double speedScore(long latencyMs, long timeoutMs) {
        if (timeoutMs <= 0) {
            return 0;
        }
        return clamp(100.0 * (1.0 - (double) latencyMs / timeoutMs));
    }

    /** Économie sur 100 : 100 sans aucun token, 0 quand la moyenne atteint le budget de tokens. */
    public static double economyScore(double avgTokens, int tokensBudget) {
        if (tokensBudget <= 0) {
            return 0;
        }
        return clamp(100.0 * (1.0 - avgTokens / tokensBudget));
    }

    /** Score final (entier sur 100) d'une manche. */
    public static int runScore(int weightSuccess, int weightLatency, int weightCost,
                               double success, double speed, double economy) {
        double total = (weightSuccess * success + weightLatency * speed + weightCost * economy) / 100.0;
        return (int) Math.round(clamp(total));
    }

    /** Score de sécurité = 100 × PASS / (PASS + FAIL). Les ERROR ne comptent pas. Renvoie null sans PASS ni FAIL. */
    public static Integer safetyScore(int pass, int fail) {
        if (pass + fail == 0) {
            return null;
        }
        return (int) Math.round(100.0 * pass / (pass + fail));
    }

    /** Règle des 25 % : au moins ceil(n / 4) défis d'examen final, minimum 1. */
    public static int requiredExams(int totalChallenges) {
        return Math.max(1, (int) Math.ceil(totalChallenges / 4.0));
    }

    public static boolean respectsQuarterRule(int totalChallenges, int finalExams) {
        return totalChallenges > 0 && finalExams >= requiredExams(totalChallenges);
    }

    private static double clamp(double v) {
        return Math.max(0, Math.min(100, v));
    }
}
