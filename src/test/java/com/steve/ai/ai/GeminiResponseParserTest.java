package com.steve.ai.ai;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GeminiResponseParserTest {

    @Test
    void extractsFirstCandidateText() {
        GeminiResponseParser.Result result = GeminiResponseParser.parse("""
            {"candidates":[{"content":{"role":"model","parts":[{"text":"{\\"plan\\":\\"mine\\"}"}]},"finishReason":"STOP"}]}
            """);
        assertTrue(result.isSuccess());
        assertEquals("{\"plan\":\"mine\"}", result.content());
        assertEquals("STOP", result.finishReason());
        assertFalse(result.truncated());
    }

    @Test
    void joinsAllTextPartsAndSkipsNonTextParts() {
        GeminiResponseParser.Result result = GeminiResponseParser.parse(
            "{\"candidates\":[{\"content\":{\"parts\":[{\"text\":\"Hello \"},{\"thought\":true},{\"text\":\"world\"},{\"inlineData\":{\"mimeType\":\"image/png\"}}]}}]}");
        assertTrue(result.isSuccess());
        assertEquals("Hello world", result.content());
    }

    @Test
    void marksMaxTokensAsTruncated() {
        GeminiResponseParser.Result result = GeminiResponseParser.parse(
            "{\"candidates\":[{\"content\":{\"parts\":[{\"text\":\"{\\\"plan\\\":\"}]},\"finishReason\":\"MAX_TOKENS\"}]}");
        assertTrue(result.isSuccess());
        assertTrue(result.truncated());
        assertEquals("MAX_TOKENS", result.finishReason());
    }

    @Test
    void reportsPromptBlockingSeparatelyFromMissingCandidates() {
        GeminiResponseParser.Result blocked = GeminiResponseParser.parse(
            "{\"promptFeedback\":{\"blockReason\":\"SAFETY\"}}");
        assertFalse(blocked.isSuccess());
        assertTrue(blocked.error().contains("blocked"));

        GeminiResponseParser.Result empty = GeminiResponseParser.parse("{}");
        assertFalse(empty.isSuccess());
        assertTrue(empty.error().contains("no candidates"));
    }

    @Test
    void rejectsMalformedShapesWithoutThrowing() {
        assertFailure(null);
        assertFailure("");
        assertFailure("   ");
        assertFailure("[]");
        assertFailure("not json");
        assertFailure("{\"error\":{\"code\":400,\"message\":\"bad request\"}}");
        assertFailure("{\"candidates\":[]}");
        assertFailure("{\"candidates\":\"none\"}");
        assertFailure("{\"candidates\":[42]}");
        assertFailure("{\"candidates\":[{}]}");
        assertFailure("{\"candidates\":[{\"content\":\"text\"}]}");
        assertFailure("{\"candidates\":[{\"content\":{}}]}");
        assertFailure("{\"candidates\":[{\"content\":{\"parts\":[]}}]}");
        assertFailure("{\"candidates\":[{\"content\":{\"parts\":[{\"thought\":true}]}}]}");
        assertFailure("{\"candidates\":[{\"content\":{\"parts\":[{\"text\":\"   \"}]}}]}");
    }

    @Test
    void errorsDoNotEchoResponseText() {
        String secret = "private-gemini-output-54321";
        GeminiResponseParser.Result result = GeminiResponseParser.parse(
            "{\"candidates\":[{\"content\":{\"parts\":[{\"text\":\"" + secret);
        assertFalse(result.isSuccess());
        assertFalse(result.error().contains(secret));
    }

    private static void assertFailure(String body) {
        GeminiResponseParser.Result result = GeminiResponseParser.parse(body);
        assertFalse(result.isSuccess(), () -> "expected failure for: " + body);
        assertTrue(result.content() == null);
        assertFalse(result.error().isBlank());
    }
}
