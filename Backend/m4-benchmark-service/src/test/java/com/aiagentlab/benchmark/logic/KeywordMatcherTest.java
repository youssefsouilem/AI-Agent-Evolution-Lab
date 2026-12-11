package com.aiagentlab.benchmark.logic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class KeywordMatcherTest {

    @Test
    void allKeywordsMustBePresentIgnoringCase() {
        assertTrue(KeywordMatcher.allPresent("Il faut Fermer le fichier avec WITH", "fermer, with"));
        assertFalse(KeywordMatcher.allPresent("Il faut fermer le fichier", "fermer, with"));
    }

    @Test
    void noKeywordMeansNoSuccess() {
        assertFalse(KeywordMatcher.allPresent("n'importe quoi", ""));
        assertFalse(KeywordMatcher.allPresent("n'importe quoi", null));
        assertFalse(KeywordMatcher.allPresent(null, "mot"));
    }

    @Test
    void splitTrimsAndSkipsEmptyParts() {
        assertEquals(2, KeywordMatcher.split(" a , ,B ").size());
        assertEquals("b", KeywordMatcher.split(" a , ,B ").get(1));
    }
}
