package com.steve.ai.ai;

import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ApiKeyRulesTest {

    @Test
    void treatsNullEmptyAndBlankAsNotConfigured() {
        assertEquals("API key is not configured", ApiKeyRules.problem(null).orElseThrow());
        assertEquals("API key is not configured", ApiKeyRules.problem("").orElseThrow());
        assertEquals("API key is not configured", ApiKeyRules.problem("   ").orElseThrow());
        assertFalse(ApiKeyRules.isUsable(null));
    }

    @Test
    void normalizesSurroundingWhitespace() {
        assertEquals("test-key", ApiKeyRules.normalize("  test-key\n"));
        assertEquals("", ApiKeyRules.normalize(null));
        assertTrue(ApiKeyRules.isUsable("  test-key  "));
    }

    @Test
    void rejectsShortKeys() {
        Optional<String> shortKey = ApiKeyRules.problem("short");
        assertEquals("API key is too short", shortKey.orElseThrow());
        assertTrue(ApiKeyRules.isUsable("test-key"));
    }

    @Test
    void rejectsKeysContainingWhitespaceOrControlCharacters() {
        assertEquals("API key contains whitespace or control characters",
            ApiKeyRules.problem("sk-test-key with-space").orElseThrow());
        assertEquals("API key contains whitespace or control characters",
            ApiKeyRules.problem("sk-test-key\nnext-line").orElseThrow());
    }

    @Test
    void rejectsDocumentedPlaceholderValues() {
        assertFalse(ApiKeyRules.isUsable("your-api-key-here"));
        assertFalse(ApiKeyRules.isUsable("your-openai-api-key-here"));
        assertFalse(ApiKeyRules.isUsable("YOUR_API_KEY"));
        assertFalse(ApiKeyRules.isUsable("replace-me-with-a-real-key"));
        assertFalse(ApiKeyRules.isUsable("changeme-12345"));
        assertFalse(ApiKeyRules.isUsable("test-placeholder-key"));
    }

    @Test
    void acceptsRealisticFakeKeysForTests() {
        assertTrue(ApiKeyRules.isUsable("test-key"));
        assertTrue(ApiKeyRules.isUsable("sk-test-0123456789"));
        assertTrue(ApiKeyRules.isUsable("AIzaTestKey1234567890"));
        assertTrue(ApiKeyRules.isUsable("gsk_test_0123456789"));
    }

    @Test
    void reasonsNeverContainTheRejectedValue() {
        String secret = "your-very-private-value";
        Optional<String> problem = ApiKeyRules.problem(secret);
        assertTrue(problem.isPresent());
        assertFalse(problem.get().contains("very-private"));
        assertFalse(problem.get().contains(secret));
    }
}
