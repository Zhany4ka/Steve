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
    void hasParametersRequiresEveryKey() {
        Task task = new Task("pathfind", Map.of("x", 1, "y", 2, "z", 3));
        assertTrue(task.hasParameters("x", "y", "z"));
        assertTrue(!task.hasParameters("x", "y", "z", "w"));
    }

    @Test
    void toStringIncludesActionAndParameters() {
        String text = new Task("attack", Map.of("target", "hostile")).toString();
        assertTrue(text.contains("attack"));
        assertTrue(text.contains("hostile"));
    }
}
