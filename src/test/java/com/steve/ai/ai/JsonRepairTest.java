package com.steve.ai.ai;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class JsonRepairTest {

    @Test
    void leavesValidJsonUnchanged() {
        String valid = "{\"reasoning\":\"a, b: {c}\",\"plan\":\"mine\",\"tasks\":[{\"action\":\"mine\"}]}";
        assertEquals(valid, JsonRepair.repair(valid));
    }

    @Test
    void escapesRawNewlinesInsideStrings() {
        String broken = "{\"reasoning\":\"line one\nline two\",\"plan\":\"x\"}";
        assertEquals("{\"reasoning\":\"line one\\nline two\",\"plan\":\"x\"}", JsonRepair.repair(broken));
    }

    @Test
    void escapesTabsAndControlCharactersInsideStrings() {
        String broken = "{\"reasoning\":\"a\tb\u0001c\"}";
        assertEquals("{\"reasoning\":\"a\\tb\\u0001c\"}", JsonRepair.repair(broken));
    }

    @Test
    void keepsWhitespaceOutsideStrings() {
        String valid = "{\n  \"a\": 1\n}";
        assertEquals(valid, JsonRepair.repair(valid));
    }

    @Test
    void insertsCommaBetweenAdjacentObjectsInArrays() {
        String broken = "{\"tasks\":[{\"action\":\"mine\"}{\"action\":\"build\"}]}";
        assertEquals("{\"tasks\":[{\"action\":\"mine\"},{\"action\":\"build\"}]}", JsonRepair.repair(broken));
    }

    @Test
    void insertsCommaBetweenAdjacentArrays() {
        String broken = "{\"dimensions\":[[1,2][3,4]]}";
        assertEquals("{\"dimensions\":[[1,2],[3,4]]}", JsonRepair.repair(broken));
    }

    @Test
    void insertsCommaBetweenStringValuesSeparatedByWhitespace() {
        String broken = "{\"blocks\":[\"oak_planks\" \"cobblestone\"]}";
        assertEquals("{\"blocks\":[\"oak_planks\", \"cobblestone\"]}", JsonRepair.repair(broken));
    }

    @Test
    void insertsCommaAfterNumberBeforeNextQuotedKey() {
        String broken = "{\"quantity\": 8 \"block\": \"iron\"}";
        assertEquals("{\"quantity\": 8, \"block\": \"iron\"}", JsonRepair.repair(broken));
    }

    @Test
    void removesTrailingCommasInObjectsAndArrays() {
        assertEquals("{\"a\":1}", JsonRepair.repair("{\"a\":1,}"));
        assertEquals("{\"a\":[1,2]}", JsonRepair.repair("{\"a\":[1,2,]}"));
    }

    @Test
    void doesNotTouchCommasOrBracesInsideStrings() {
        String valid = "{\"reasoning\":\"a,} and [ plus \\\"quoted\\\" text\",\"plan\":\"x\"}";
        // The string content contains JSON punctuation but the payload is valid; nothing changes.
        assertEquals(valid, JsonRepair.repair(valid));
    }

    @Test
    void handlesCombinedDamage() {
        String broken = "{\"reasoning\":\"first\nsecond\",\"tasks\":[{\"action\":\"mine\"},]}";
        assertEquals("{\"reasoning\":\"first\\nsecond\",\"tasks\":[{\"action\":\"mine\"}]}", JsonRepair.repair(broken));
    }

    @Test
    void returnsNullAndEmptyUnchanged() {
        assertNull(JsonRepair.repair(null));
        assertEquals("", JsonRepair.repair(""));
    }
}
