package com.steve.ai.ai;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JsonObjectExtractorTest {

    @Test
    void returnsPlainObjectUnchanged() {
        String json = "{\"reasoning\":\"ok\",\"plan\":\"Mine\",\"tasks\":[]}";
        assertEquals(json, JsonObjectExtractor.extractFirst(json));
    }

    @Test
    void stripsJsonFenceWithWindowsLineEndings() {
        String raw = "```json\r\n{\"plan\":\"Mine\",\"tasks\":[]}\r\n```";
        assertEquals("{\"plan\":\"Mine\",\"tasks\":[]}", JsonObjectExtractor.extractFirst(raw));
    }

    @Test
    void stripsGenericAndUppercaseFences() {
        assertEquals("{\"a\":1}", JsonObjectExtractor.extractFirst("```\n{\"a\":1}\n```"));
        assertEquals("{\"a\":1}", JsonObjectExtractor.extractFirst("```JSON\n{\"a\":1}\n```"));
    }

    @Test
    void findsFencedBlockSurroundedByProse() {
        String raw = "Sure! Here is the plan:\n```json\n{\"plan\":\"Build\",\"tasks\":[]}\n```\nLet me know.";
        assertEquals("{\"plan\":\"Build\",\"tasks\":[]}", JsonObjectExtractor.extractFirst(raw));
    }

    @Test
    void findsBareObjectEmbeddedInProse() {
        String raw = "Plan: {\"plan\":\"Build\",\"tasks\":[]} done";
        assertEquals("{\"plan\":\"Build\",\"tasks\":[]}", JsonObjectExtractor.extractFirst(raw));
    }

    @Test
    void ignoresBracesInsideStrings() {
        String json = "{\"reasoning\":\"use } and { carefully\",\"tasks\":[]}";
        assertEquals(json, JsonObjectExtractor.extractFirst("Answer: " + json + " trailing"));
    }

    @Test
    void handlesEscapedQuotesInsideStrings() {
        String json = "{\"reasoning\":\"he said \\\"hi\\\"\",\"plan\":\"x\"}";
        assertEquals(json, JsonObjectExtractor.extractFirst(json));
    }

    @Test
    void toleratesUnterminatedFence() {
        String raw = "```json\n{\"plan\":\"Mine\",\"tasks\":[]}";
        assertEquals("{\"plan\":\"Mine\",\"tasks\":[]}", JsonObjectExtractor.extractFirst(raw));
    }

    @Test
    void returnsNullForEmptyOrNullInput() {
        assertNull(JsonObjectExtractor.extractFirst(null));
        assertNull(JsonObjectExtractor.extractFirst(""));
        assertNull(JsonObjectExtractor.extractFirst("   "));
    }

    @Test
    void returnsNullForUnterminatedObject() {
        assertNull(JsonObjectExtractor.extractFirst("{\"plan\":\"Mine\""));
    }

    @Test
    void doesNotMineObjectsOutOfATopLevelArray() {
        List<String> candidates = JsonObjectExtractor.candidates("[{\"action\":\"mine\"},{\"action\":\"build\"}]");
        assertTrue(candidates.isEmpty());
    }

    @Test
    void skipsProseBracesAndFindsTheRealObject() {
        String raw = "Here {not json} is the plan: {\"plan\":\"Build\",\"tasks\":[]}";
        List<String> candidates = JsonObjectExtractor.candidates(raw);
        assertFalse(candidates.isEmpty());
        assertTrue(candidates.contains("{\"plan\":\"Build\",\"tasks\":[]}"));
    }

    @Test
    void stripsByteOrderMark() {
        assertEquals("{\"a\":1}", JsonObjectExtractor.extractFirst("\uFEFF  {\"a\":1}"));
    }

    @Test
    void keepsNestedObjectsIntact() {
        String json = "{\"tasks\":[{\"action\":\"mine\",\"parameters\":{\"block\":\"iron\"}}]}";
        assertEquals(json, JsonObjectExtractor.extractFirst("Result: " + json));
    }
}
