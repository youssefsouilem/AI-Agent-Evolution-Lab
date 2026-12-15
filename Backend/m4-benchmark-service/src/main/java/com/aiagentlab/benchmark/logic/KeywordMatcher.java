package com.aiagentlab.benchmark.logic;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Notation KEYWORD : tous les mots-clés attendus doivent apparaître dans la réponse (sans tenir compte des majuscules). */
public final class KeywordMatcher {

    private KeywordMatcher() {
    }

    public static List<String> split(String expectedKeywords) {
        List<String> out = new ArrayList<>();
        if (expectedKeywords == null) {
            return out;
        }
        for (String part : expectedKeywords.split(",")) {
            String k = part.trim().toLowerCase(Locale.ROOT);
            if (!k.isEmpty()) {
                out.add(k);
            }
        }
        return out;
    }

    /** Faux si aucun mot-clé n'est défini : sans critère, on ne peut pas réussir un défi. */
    public static boolean allPresent(String output, String expectedKeywords) {
        List<String> keywords = split(expectedKeywords);
        if (keywords.isEmpty() || output == null) {
            return false;
        }
        String text = output.toLowerCase(Locale.ROOT);
        for (String k : keywords) {
            if (!text.contains(k)) {
                return false;
            }
        }
        return true;
    }
}
