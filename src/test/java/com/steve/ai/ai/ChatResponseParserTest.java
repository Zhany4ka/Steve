package com.steve.ai.ai;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ChatResponseParserTest {

    @Test
    void extractsAssistantContent() {
        ChatResponseParser.Result result = ChatResponseParser.parse("""
            {"choices":[{"index":0,"message":{"role":"assistant","content":"{\\"plan\\":\\"mine\\"}"},"finish_reason":"stop"}]}
            """);
        assertTrue(result.isSuccess());
        assertEquals("{\"plan\":\"mine\"}", result.content());
        assertEquals("stop", result.finishReason());
        assertFalse(result.truncated());
    }

    @Test
    void marksLengthFinishAsTruncatedButStillReturnsContent() {
        ChatResponseParser.Result result = ChatResponseParser.parse(
            "{\"choices\":[{\"message\":{\"content\":\"{\\\"plan\\\":\"},\"finish_reason\":\"length\"}]}");
        assertTrue(result.isSuccess());
        assertTrue(result.truncated());
        assertEquals("length", result.finishReason());
    }

    @Test
    void toleratesMissingFinishReason() {
        ChatResponseParser.Result result = ChatResponseParser.parse(
            "{\"choices\":[{\"message\":{\"content\":\"ok\"}}]}");
        assertTrue(result.isSuccess());
        assertEquals("", result.finishReason());
        assertFalse(result.truncated());
    }

    @Test
    void rejectsErrorObjectsAndMalformedBodiesWithoutThrowing() {
        assertFailure("{}");
        assertFailure("[]");
        assertFailure("not json");
        assertFailure("");
        assertFailure("   ");
        assertFailure(null);
        assertFailure("{\"choices\":[]}");
        assertFailure("{\"choices\":\"none\"}");
        assertFailure("{\"choices\":[42]}");
        assertFailure("{\"choices\":[{}]}");
        assertFailure("{\"choices\":[{\"message\":\"text\"}]}");
        assertFailure("{\"choices\":[{\"message\":{\"content\":null}}]}");
        assertFailure("{\"choices\":[{\"message\":{\"content\":[\"a\"]}}]}");
        assertFailure("{\"choices\":[{\"message\":{\"content\":\"   \"}}]}");
        assertFailure("{\"error\":{\"message\":\"bad key\"}}");
    }

    @Test
    void errorsDoNotEchoResponseText() {
        String secret = "private-model-output-98765";
        ChatResponseParser.Result result = ChatResponseParser.parse(
            "{\"choices\":[{\"message\":{\"content\":\"" + secret);
        assertFalse(result.isSuccess());
        assertFalse(result.error().contains(secret));
    }

    @Test
    void keepsWhitespaceInContentForDownstreamParsing() {
        ChatResponseParser.Result result = ChatResponseParser.parse(
            "{\"choices\":[{\"message\":{\"content\":\"  plan  \"}}]}");
        assertTrue(result.isSuccess());
        assertEquals("  plan  ", result.content());
    }

    private static void assertFailure(String body) {
        ChatResponseParser.Result result = ChatResponseParser.parse(body);
        assertFalse(result.isSuccess(), () -> "expected failure for: " + body);
        assertTrue(result.content() == null);
        assertFalse(result.error().isBlank());
    }
}
