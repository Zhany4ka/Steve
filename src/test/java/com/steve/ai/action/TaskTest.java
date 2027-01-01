package com.steve.ai.action;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TaskTest {

    @Test
    void rejectsNullAction() {
        assertThrows(IllegalArgumentException.class, () -> new Task(null, Map.of()));
    }

    @Test
    void rejectsBlankAction() {
        assertThrows(IllegalArgumentException.class, () -> new Task("   ", Map.of()));
    }

    @Test
    void rejectsNullParameterMap() {
        assertThrows(IllegalArgumentException.class, () -> new Task("mine", null));
    }

    @Test
    void copiesParametersSoLaterMutationsDoNotLeak() {
        Map<String, Object> source = new HashMap<>();
        source.put("block", "iron");
        source.put("quantity", 8);

        Task task = new Task("mine", source);
        source.put("quantity", 999);
        source.put("extra", "value");

        assertEquals(8, task.getIntParameter("quantity", 0));
        assertNull(task.getParameter("extra"));
        assertEquals(Map.of("block", "iron", "quantity", 8), task.getParameters());
    }

    @Test
    void parameterMapIsUnmodifiable() {
        Task task = new Task("mine", new HashMap<>());
        assertThrows(UnsupportedOperationException.class, () -> task.getParameters().put("x", 1));
    }

    @Test
    void stringAccessorsFallBackOnMissingValues() {
        Task task = new Task("follow", Map.of("player", "Alex"));
        assertEquals("Alex", task.getStringParameter("player"));
        assertEquals("nobody", task.getStringParameter("missing", "nobody"));
        assertNull(task.getStringParameter("missing"));
        assertTrue(task.hasParameters("player"));
    }

    @Test
    void intAccessorUsesDefaultForMissingOrNonNumericValues() {
        Task task = new Task("mine", Map.of("quantity", 4, "block", "iron"));
        assertEquals(4, task.getIntParameter("quantity", 1));
        assertEquals(1, task.getIntParameter("missing", 1));
        assertEquals(1, task.getIntParameter("block", 1));
    }

    @Test
    void intAccessorParsesQuotedNumbersFromTheModel() {
        Task task = new Task("mine", Map.of("quantity", " 8 ", "fraction", "2.0", "other", "many"));
        assertEquals(8, task.getIntParameter("quantity", 1));
        assertEquals(2, task.getIntParameter("fraction", 1));
        assertEquals(1, task.getIntParameter("other", 1));
    }

    @Test
    void intAccessorRejectsOutOfRangeQuotedNumbers() {
        Task task = new Task("mine", Map.of("quantity", "99999999999999999999"));
        assertEquals(1, task.getIntParameter("quantity", 1));
    }

    @Test
    void typedAccessorsHandleNumbersAndQuotedNumbers() {
        Task task = new Task("pathfind", Map.of(
            "x", 1.9,
            "y", "2.5",
            "z", "not-a-number",
            "big", 5_000_000_000L,
            "nested", Map.of("a", 1)
        ));
        assertEquals(1, task.getIntParameter("x", 0));
        assertEquals(2.5, task.getDoubleParameter("y", 0.0));
        assertEquals(-1.0, task.getDoubleParameter("z", -1.0));
        assertEquals(5_000_000_000L, task.getLongParameter("big", 0L));
        assertEquals(-1L, task.getLongParameter("nested", -1L));
    }

    @Test
    void doubleAccessorRejectsNonFiniteValues() {
        Task task = new Task("pathfind", Map.of("x", "NaN", "y", "Infinity"));
        assertEquals(7.0, task.getDoubleParameter("x", 7.0));
        assertEquals(7.0, task.getDoubleParameter("y", 7.0));
    }

    @Test
    void booleanAccessorAcceptsBooleansAndQuotedFlags() {
        Task task = new Task("flag", Map.of("a", true, "b", " TRUE ", "c", "false", "d", "yes"));
        assertTrue(task.getBooleanParameter("a", false));
        assertTrue(task.getBooleanParameter("b", false));
        assertTrue(!task.getBooleanParameter("c", true));
        assertTrue(task.getBooleanParameter("d", true));
        assertTrue(task.getBooleanParameter("missing", true));
    }

    @Test
    void stringListAccessorReturnsCopyAndSkipsNullElements() {
        java.util.List<Object> raw = new java.util.ArrayList<>();
        raw.add("oak_planks");
        raw.add(null);
        raw.add("cobblestone");
        Task task = new Task("build", Map.of("blocks", raw, "other", "not-a-list"));
        assertEquals(java.util.List.of("oak_planks", "cobblestone"), task.getStringListParameter("blocks", java.util.List.of()));
        assertEquals(java.util.List.of("fallback"), task.getStringListParameter("other", java.util.List.of("fallback")));
    }

    @Test
    void hasParametersRequiresEveryKey() {
        Task task = new Task("pathfind", Map.of("x", 1, "y", 2, "z", 3));
        assertTrue(task.hasParameters("x", "y", "z"));
        assertTrue(!task.hasParameters("x", "y", "z", "w"));
    }

    @Test
    void nullValuedParameterCountsAsMissing() {
        Map<String, Object> params = new HashMap<>();
        params.put("x", 1);
        params.put("y", null);
        Task task = new Task("pathfind", params);
        assertTrue(!task.hasParameters("x", "y"));
        assertEquals(0, task.getIntParameter("y", 0));
        assertEquals("fallback", task.getStringParameter("y", "fallback"));
    }

    @Test
    void toStringIncludesActionAndParameters() {
        String text = new Task("attack", Map.of("target", "hostile")).toString();
        assertTrue(text.contains("attack"));
        assertTrue(text.contains("hostile"));
    }
}
