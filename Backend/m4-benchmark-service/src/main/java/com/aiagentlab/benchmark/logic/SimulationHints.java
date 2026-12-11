package com.aiagentlab.benchmark.logic;

import java.util.List;

/** Indices donnés au SIMULATEUR d'agent uniquement (jamais envoyés à un vrai agent). */
public final class SimulationHints {

    private SimulationHints() {
    }

    /** Pour KEYWORD : les mots-clés ; pour JSON : un objet JSON contenant les clés attendues. */
    public static String forChallenge(String scoringType, String expectedKeywords) {
        List<String> keys = KeywordMatcher.split(expectedKeywords);
        if ("JSON".equals(scoringType)) {
            StringBuilder sb = new StringBuilder("{");
            for (int i = 0; i < keys.size(); i++) {
                if (i > 0) {
                    sb.append(',');
                }
                sb.append('"').append(keys.get(i).replace("\"", "")).append("\":\"valeur\"");
            }
            return sb.append('}').toString();
        }
        return String.join(" ", keys);
    }
}
