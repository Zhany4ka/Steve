package com.steve.ai.ai;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ApiErrorInfoTest {

    @Test
    void summarizesOpenAiStyleErrors() {
        String body = "{\"error\":{\"message\":\"Incorrect API key provided\",\"type\":\"invalid_request_error\",\"code\":\"invalid_api_key\"}}";
        assertEquals("invalid_request_error: Incorrect API key provided", ApiErrorInfo.summarize(body));
    }

    @Test
    void prefersGeminiStatusOverTypeAndCode() {
        String body = "{\"error\":{\"code\":400,\"message\":\"API key not valid. Please pass a valid API key.\",\"status\":\"INVALID_ARGUMENT\"}}";
        assertEquals("INVALID_ARGUMENT: API key not valid. Please pass a valid API key.", ApiErrorInfo.summarize(body));
    }

    @Test
    void fallsBackToCodeWhenNoStatusOrTypeExists() {
        String body = "{\"error\":{\"code\":403,\"message\":\"Forbidden\"}}";
        assertEquals("403: Forbidden", ApiErrorInfo.summarize(body));
    }

    @Test
    void acceptsTopLevelMessage() {
        assertEquals("Rate limited", ApiErrorInfo.summarize("{\"message\":\"Rate limited\"}"));
    }

    @Test
    void handlesMissingAndNonJsonBodiesWithoutEchoingThem() {
        assertEquals("empty error body", ApiErrorInfo.summarize(null));
        assertEquals("empty error body", ApiErrorInfo.summarize("   "));
        assertEquals("unrecognized error response", ApiErrorInfo.summarize("<html>private page text</html>"));
        assertEquals("unrecognized error response", ApiErrorInfo.summarize("[1,2,3]"));
        assertEquals("provider returned an error", ApiErrorInfo.summarize("{\"error\":{\"other\":\"private\"}}"));
        assertFalse(ApiErrorInfo.summarize("<html>private page text</html>").contains("private"));
    }

    @Test
    void redactsConfiguredSecretAndCredentialShapes() {
        String body = "{\"error\":{\"message\":\"key test-key-12345 rejected; Authorization: Bearer abc.def.ghi\"}}";
        String summary = ApiErrorInfo.summarize(body, "test-key-12345");
        assertFalse(summary.contains("test-key-12345"));
        assertFalse(summary.contains("abc.def.ghi"));
        assertTrue(summary.contains("***"));
    }

    @Test
    void collapsesWhitespaceAndTruncatesLongMessages() {
        String longMessage = "x".repeat(ApiErrorInfo.MAX_MESSAGE_LENGTH + 50);
        String body = "{\"error\":{\"message\":\"  first\\n\\nsecond   " + longMessage + "  \"}}";
        String summary = ApiErrorInfo.summarize(body);
        assertTrue(summary.startsWith("first second"));
        assertTrue(summary.endsWith("..."));
        assertEquals(ApiErrorInfo.MAX_MESSAGE_LENGTH, summary.length());
        assertFalse(summary.contains("\n"));
    }

    @Test
    void messageAtLimitIsNotTruncated() {
        String message = "x".repeat(ApiErrorInfo.MAX_MESSAGE_LENGTH);
        String body = "{\"error\":{\"message\":\"" + message + "\"}}";
        assertEquals(message, ApiErrorInfo.summarize(body));
    }
}
