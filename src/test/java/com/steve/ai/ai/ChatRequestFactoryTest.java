package com.steve.ai.ai;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ChatRequestFactoryTest {

    @Test
    void openAiBodyContainsModelSamplingAndBothMessages() {
        JsonObject body = ChatRequestFactory.openAiCompatible(
            " gpt-4o-mini ", 0.3, 512, "system text", "user text");

        assertEquals("gpt-4o-mini", body.get("model").getAsString());
        assertEquals(0.3, body.get("temperature").getAsDouble());
        assertEquals(512, body.get("max_tokens").getAsInt());

        JsonArray messages = body.getAsJsonArray("messages");
        assertEquals(2, messages.size());
        assertEquals("system", messages.get(0).getAsJsonObject().get("role").getAsString());
        assertEquals("system text", messages.get(0).getAsJsonObject().get("content").getAsString());
        assertEquals("user", messages.get(1).getAsJsonObject().get("role").getAsString());
        assertEquals("user text", messages.get(1).getAsJsonObject().get("content").getAsString());
    }

    @Test
    void geminiBodyUsesDedicatedSystemInstructionAndGenerationConfig() {
        JsonObject body = ChatRequestFactory.gemini(1.1, 2048, "system text", "user text");

        assertFalse(body.has("messages"));
        assertFalse(body.has("model"));

        JsonObject systemInstruction = body.getAsJsonObject("systemInstruction");
        assertEquals("system text",
            systemInstruction.getAsJsonArray("parts").get(0).getAsJsonObject().get("text").getAsString());

        JsonArray contents = body.getAsJsonArray("contents");
        assertEquals(1, contents.size());
        JsonObject userContent = contents.get(0).getAsJsonObject();
        assertEquals("user", userContent.get("role").getAsString());
        assertEquals("user text",
            userContent.getAsJsonArray("parts").get(0).getAsJsonObject().get("text").getAsString());

        JsonObject config = body.getAsJsonObject("generationConfig");
        assertEquals(1.1, config.get("temperature").getAsDouble());
        assertEquals(2048, config.get("maxOutputTokens").getAsInt());
    }

    @Test
    void geminiKeepsSystemPromptOutOfTheUserTurn() {
        JsonObject body = ChatRequestFactory.gemini(0.7, 100, "SYSTEM_MARKER", "USER_MARKER");
        String serialized = body.toString();
        assertTrue(serialized.contains("SYSTEM_MARKER"));
        assertTrue(serialized.contains("USER_MARKER"));
        JsonObject userPart = body.getAsJsonArray("contents").get(0).getAsJsonObject()
            .getAsJsonArray("parts").get(0).getAsJsonObject();
        assertEquals("USER_MARKER", userPart.get("text").getAsString());
    }

    @Test
    void rejectsInvalidModelNames() {
        assertThrows(IllegalArgumentException.class,
            () -> ChatRequestFactory.openAiCompatible(null, 0.7, 100, "s", "u"));
        assertThrows(IllegalArgumentException.class,
            () -> ChatRequestFactory.openAiCompatible("bad model", 0.7, 100, "s", "u"));
        assertThrows(IllegalArgumentException.class,
            () -> ChatRequestFactory.openAiCompatible("", 0.7, 100, "s", "u"));
    }

    @Test
    void rejectsOutOfRangeSamplingSettings() {
        assertThrows(IllegalArgumentException.class,
            () -> ChatRequestFactory.openAiCompatible("gpt-4o", -0.1, 100, "s", "u"));
        assertThrows(IllegalArgumentException.class,
            () -> ChatRequestFactory.openAiCompatible("gpt-4o", 2.1, 100, "s", "u"));
        assertThrows(IllegalArgumentException.class,
            () -> ChatRequestFactory.openAiCompatible("gpt-4o", Double.NaN, 100, "s", "u"));
        assertThrows(IllegalArgumentException.class,
            () -> ChatRequestFactory.openAiCompatible("gpt-4o", 0.7, 0, "s", "u"));
        assertThrows(IllegalArgumentException.class,
            () -> ChatRequestFactory.openAiCompatible("gpt-4o", 0.7, 65_537, "s", "u"));
        assertThrows(IllegalArgumentException.class,
            () -> ChatRequestFactory.gemini(0.7, 0, "s", "u"));
        assertThrows(IllegalArgumentException.class,
            () -> ChatRequestFactory.gemini(Double.POSITIVE_INFINITY, 100, "s", "u"));
    }

    @Test
    void acceptsBoundarySamplingValues() {
        JsonObject low = ChatRequestFactory.openAiCompatible("gpt-4o", 0.0, 1, "s", "u");
        assertEquals(0.0, low.get("temperature").getAsDouble());
        assertEquals(1, low.get("max_tokens").getAsInt());
        JsonObject high = ChatRequestFactory.gemini(2.0, 65_536, "s", "u");
        assertEquals(2.0, high.getAsJsonObject("generationConfig").get("temperature").getAsDouble());
    }

    @Test
    void rejectsNullPrompts() {
        assertThrows(IllegalArgumentException.class,
            () -> ChatRequestFactory.openAiCompatible("gpt-4o", 0.7, 100, null, "u"));
        assertThrows(IllegalArgumentException.class,
            () -> ChatRequestFactory.gemini(0.7, 100, "s", null));
    }

    @Test
    void eachCallReturnsAnIndependentBody() {
        JsonObject first = ChatRequestFactory.openAiCompatible("gpt-4o", 0.7, 100, "s1", "u1");
        JsonObject second = ChatRequestFactory.openAiCompatible("gpt-4o", 0.7, 100, "s2", "u2");
        first.getAsJsonArray("messages").remove(0);
        assertEquals(2, second.getAsJsonArray("messages").size());
    }
}
