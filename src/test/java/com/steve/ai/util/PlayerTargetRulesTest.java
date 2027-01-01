package com.steve.ai.util;

import org.junit.jupiter.api.Test;

import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlayerTargetRulesTest {

    @Test
    void exactMatchingIsCaseInsensitiveAndTrimmed() {
        assertTrue(PlayerTargetRules.matchesExact("Alex", "alex"));
        assertTrue(PlayerTargetRules.matchesExact("  Alex ", "Alex"));
        assertTrue(PlayerTargetRules.matchesExact("Alex_2", "alex_2"));
        assertFalse(PlayerTargetRules.matchesExact("Alex", "Bob"));
        assertFalse(PlayerTargetRules.matchesExact("Alex", "Alexa"));
        assertFalse(PlayerTargetRules.matchesExact(null, "Alex"));
        assertFalse(PlayerTargetRules.matchesExact("Alex", null));
    }

    @Test
    void nullBlankMeAndYouArePlaceholders() {
        for (String name : new String[]{null, "", "   "}) {
            assertTrue(PlayerTargetRules.isFallbackPlaceholder(name), String.valueOf(name));
        }
        for (String name : new String[]{"me", "ME", "you", "You", "self", "nearest", "nearest_player", "player", "PLAYER"}) {
            assertTrue(PlayerTargetRules.isFallbackPlaceholder(name), name);
        }
    }

    @Test
    void promptPlaceholderAndModelGuessesInAnyCaseAreRecognised() {
        for (String name : new String[]{
            "USE_NEARBY_PLAYER_NAME", "use_nearby_player_name", "PlayerName", "playername",
            "<player>", "{player}", "the nearest player", "NEARBY_PLAYER"}) {
            assertTrue(PlayerTargetRules.isFallbackPlaceholder(name), name);
        }
    }

    @Test
    void ordinaryPlayerNamesAreNotPlaceholders() {
        assertFalse(PlayerTargetRules.isFallbackPlaceholder("Alex"));
        assertFalse(PlayerTargetRules.isFallbackPlaceholder("Bob"));
        assertFalse(PlayerTargetRules.isFallbackPlaceholder("Steve"));
        assertFalse(PlayerTargetRules.isFallbackPlaceholder("Notch"));
        assertFalse(PlayerTargetRules.isFallbackPlaceholder("Alex_2"));
    }

    @Test
    void placeholderDetectionIsLocaleIndependent() {
        Locale previous = Locale.getDefault();
        try {
            Locale.setDefault(Locale.forLanguageTag("tr-TR"));
            assertTrue(PlayerTargetRules.isFallbackPlaceholder("PLAYER"));
            assertTrue(PlayerTargetRules.isFallbackPlaceholder("Me"));
        } finally {
            Locale.setDefault(previous);
        }
    }
}
