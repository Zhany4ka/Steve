package com.steve.ai.ai;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConfigDiagnosticsTest {

    private static final String VALID_OPENAI = "gpt-4-turbo-preview";
    private static final String VALID_GROQ = "llama-3.1-8b-instant";
    private static final String VALID_GEMINI = "gemini-2.5-flash";

    @Test
    void validConfigurationProducesNoWarnings() {
        assertTrue(ConfigDiagnostics.check("groq", "test-key", VALID_OPENAI, VALID_GROQ, VALID_GEMINI).isEmpty());
        assertTrue(ConfigDiagnostics.check("openai", "test-key", VALID_OPENAI, VALID_GROQ, VALID_GEMINI).isEmpty());
        assertTrue(ConfigDiagnostics.check("gemini", "test-key", VALID_OPENAI, VALID_GROQ, VALID_GEMINI).isEmpty());
    }

    @Test
    void unknownProviderFallsBackToGroqWithAWarning() {
        List<String> warnings = ConfigDiagnostics.check("anthropic", "test-key",
            VALID_OPENAI, VALID_GROQ, VALID_GEMINI);
        assertEquals(1, warnings.size());
        assertTrue(warnings.get(0).contains("unknown AI provider"));
        assertTrue(warnings.get(0).contains("Groq"));
    }

    @Test
    void nullAndBlankProvidersWarnAndUseGroqModel() {
        List<String> warnings = ConfigDiagnostics.check(null, "test-key",
            "bad openai model", "bad groq model", VALID_GEMINI);
        assertEquals(2, warnings.size());
        assertTrue(warnings.stream().anyMatch(w -> w.contains("unknown AI provider")));
        assertTrue(warnings.stream().anyMatch(w -> w.contains("groq model")));
    }

    @Test
    void missingKeyWarnsWithoutEchoingTheValue() {
        List<String> warnings = ConfigDiagnostics.check("groq", "   ",
            VALID_OPENAI, VALID_GROQ, VALID_GEMINI);
        assertEquals(1, warnings.size());
        assertTrue(warnings.get(0).contains("API key"));
        assertTrue(warnings.get(0).contains("not configured"));
        assertTrue(warnings.get(0).contains("skipped"));
    }

    @Test
    void placeholderKeyWarns() {
        String placeholder = "your-api-key-here";
        List<String> warnings = ConfigDiagnostics.check("groq", placeholder,
            VALID_OPENAI, VALID_GROQ, VALID_GEMINI);
        assertEquals(1, warnings.size());
        assertTrue(warnings.get(0).contains("placeholder"));
        assertFalse(warnings.get(0).contains(placeholder));
    }

    @Test
    void selectedProviderModelIsValidatedButUnusedModelsAreIgnored() {
        List<String> openAiBad = ConfigDiagnostics.check("openai", "test-key",
            "gpt model with spaces", VALID_GROQ, VALID_GEMINI);
        assertEquals(1, openAiBad.size());
        assertTrue(openAiBad.get(0).contains("openai model"));

        List<String> openAiGoodGroqBad = ConfigDiagnostics.check("openai", "test-key",
            VALID_OPENAI, "bad;grok", VALID_GEMINI);
        assertTrue(openAiGoodGroqBad.isEmpty());

        List<String> geminiBad = ConfigDiagnostics.check("gemini", "test-key",
            VALID_OPENAI, VALID_GROQ, "gemini model!");
        assertEquals(1, geminiBad.size());
        assertTrue(geminiBad.get(0).contains("gemini model"));
    }

    @Test
    void blankSelectedModelWarns() {
        List<String> warnings = ConfigDiagnostics.check("groq", "test-key",
            VALID_OPENAI, "   ", VALID_GEMINI);
        assertEquals(1, warnings.size());
        assertTrue(warnings.get(0).contains("groq model"));
    }

    @Test
    void multipleProblemsAreAllReported() {
        List<String> warnings = ConfigDiagnostics.check("unknown", "short",
            VALID_OPENAI, "bad groq model", VALID_GEMINI);
        assertEquals(3, warnings.size());
    }

    @Test
    void warningsAreImmutable() {
        List<String> warnings = ConfigDiagnostics.check("unknown", "short", null, null, null);
        org.junit.jupiter.api.Assertions.assertThrows(UnsupportedOperationException.class,
            () -> warnings.add("extra"));
    }
}
