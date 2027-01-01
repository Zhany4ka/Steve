package com.steve.ai.ai;

import org.junit.jupiter.api.Test;

import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProviderRulesTest {

    @Test
    void knownProvidersAreCaseInsensitiveAndTrimmed() {
        assertEquals("groq", ProviderRules.normalize("  Groq "));
        assertEquals("openai", ProviderRules.normalize("OPENAI"));
        assertEquals("gemini", ProviderRules.normalize("Gemini"));
    }

    @Test
    void unknownBlankAndNullValuesFallBackToDefault() {
        assertEquals("groq", ProviderRules.normalize(null));
        assertEquals("groq", ProviderRules.normalize(""));
        assertEquals("groq", ProviderRules.normalize("   "));
        assertEquals("groq", ProviderRules.normalize("anthropic"));
        assertEquals("groq", ProviderRules.normalize("groq; DROP TABLE"));
    }

    @Test
    void normalizationIsIndependentOfDefaultLocale() {
        Locale previous = Locale.getDefault();
        try {
            Locale.setDefault(Locale.forLanguageTag("tr-TR"));
            assertEquals("openai", ProviderRules.normalize("OPENAI"));
            assertEquals("gemini", ProviderRules.normalize("GEMINI"));
        } finally {
            Locale.setDefault(previous);
        }
    }

    @Test
    void isKnownReportsUnknownValues() {
        assertTrue(ProviderRules.isKnown(" groq "));
        assertTrue(ProviderRules.isKnown("OpenAI"));
        assertFalse(ProviderRules.isKnown("other"));
        assertFalse(ProviderRules.isKnown(null));
        assertFalse(ProviderRules.isKnown(""));
    }

    @Test
    void onlyNonDefaultProvidersFallBackToGroq() {
        assertTrue(ProviderRules.shouldFallBackToDefault("openai"));
        assertTrue(ProviderRules.shouldFallBackToDefault("gemini"));
        assertFalse(ProviderRules.shouldFallBackToDefault("groq"));
        // Unknown values normalize to Groq, so there is no second request to make.
        assertFalse(ProviderRules.shouldFallBackToDefault("unknown"));
        assertFalse(ProviderRules.shouldFallBackToDefault(null));
    }
}
