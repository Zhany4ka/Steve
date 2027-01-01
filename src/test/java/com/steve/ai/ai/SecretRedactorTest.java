package com.steve.ai.ai;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SecretRedactorTest {

    @Test
    void replacesExactSecretOccurrences() {
        String redacted = SecretRedactor.redact("request failed for test-key-12345 twice: test-key-12345", "test-key-12345");
        assertEquals("request failed for *** twice: ***", redacted);
    }

    @Test
    void ignoresShortSecretsToAvoidOverRedaction() {
        assertEquals("the abc value", SecretRedactor.redact("the abc value", "abc"));
    }

    @Test
    void leavesOrdinaryTextAlone() {
        assertEquals("status 429: rate limit reached", SecretRedactor.redact("status 429: rate limit reached"));
        assertNull(SecretRedactor.redact(null));
        assertEquals("", SecretRedactor.redact(""));
    }

    @Test
    void masksBearerTokens() {
        String redacted = SecretRedactor.redact("Authorization: Bearer test-token-value");
        assertEquals("Authorization: Bearer ***", redacted);
    }

    @Test
    void masksQueryStringKeys() {
        assertEquals("url/?key=***&model=x", SecretRedactor.redact("url/?key=AIzaTestValue123456&model=x"));
        assertEquals("url?a=1&api_key=***", SecretRedactor.redact("url?a=1&api_key=test-key"));
    }

    @Test
    void masksGoogleKeyHeaderValues() {
        assertEquals("x-goog-api-key: ***", SecretRedactor.redact("x-goog-api-key: test-key-12345"));
        assertEquals("x-goog-api-key=***", SecretRedactor.redact("x-goog-api-key=test-key-12345"));
    }

    @Test
    void masksCommonKeyShapesWhenTheSecretIsUnknown() {
        assertTrue(!SecretRedactor.redact("invalid key sk-test0123456789").contains("sk-test0123456789"));
        assertTrue(!SecretRedactor.redact("invalid key gsk_test0123456789").contains("gsk_test0123456789"));
        assertTrue(!SecretRedactor.redact("invalid key AIzaTestKey12345678901234567890").contains("AIzaTestKey12345678901234567890"));
    }

    @Test
    void multipleSecretsAreAllReplaced() {
        assertEquals("a=*** b=***", SecretRedactor.redact("a=first-secret b=second-secret", "first-secret", "second-secret"));
    }
}
