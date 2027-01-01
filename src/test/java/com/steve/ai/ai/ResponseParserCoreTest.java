package com.steve.ai.ai;

import com.steve.ai.action.Task;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ResponseParserCoreTest {

    private static ResponseParserCore.ParsedPlan parseOk(String raw) {
        ResponseParserCore.ParseResult result = ResponseParserCore.parse(raw);
        assertTrue(result.isSuccess(), () -> "expected success but got: " + result.getError());
        return result.getPlan();
    }

    @Test
    void parsesReasoningPlanAndTasks() {
        String raw = """
            {"reasoning": "Need iron", "plan": "Mine iron", "tasks": [
              {"action": "mine", "parameters": {"block": "iron", "quantity": 8}}
            ]}
            """;
        ResponseParserCore.ParsedPlan plan = parseOk(raw);
        assertEquals("Need iron", plan.reasoning());
        assertEquals("Mine iron", plan.plan());
        assertEquals(1, plan.tasks().size());
        Task task = plan.tasks().get(0);
        assertEquals("mine", task.getAction());
        assertEquals("iron", task.getStringParameter("block"));
        assertEquals(8, task.getIntParameter("quantity", 0));
    }

    @Test
    void acceptsFencedResponseWithSurroundingProse() {
        String raw = "Here you go:\n```json\r\n{\"plan\": \"Build\", \"tasks\": [{\"action\": \"build\"}]}\r\n```";
        ResponseParserCore.ParsedPlan plan = parseOk(raw);
        assertEquals("Build", plan.plan());
        assertEquals("build", plan.tasks().get(0).getAction());
    }

    @Test
    void normalizesActionNames() {
        ResponseParserCore.ParsedPlan plan = parseOk("{\"tasks\":[{\"action\":\"  MiNe \"}]}");
        assertEquals("mine", plan.tasks().get(0).getAction());
    }

    @Test
    void repairsRawNewlinesAndMissingCommas() {
        String raw = "{\"reasoning\":\"first line\nsecond line\",\"tasks\":[{\"action\":\"mine\"}{\"action\":\"build\"},]}";
        ResponseParserCore.ParsedPlan plan = parseOk(raw);
        assertEquals("first line\nsecond line", plan.reasoning());
        assertEquals(List.of("mine", "build"), plan.tasks().stream().map(Task::getAction).toList());
    }

    @Test
    void keepsPrimitiveParameterTypesIncludingArrays() {
        String raw = "{\"tasks\":[{\"action\":\"build\",\"parameters\":{\"structure\":\"house\",\"dimensions\":[9,6,9],\"fast\":true,\"blocks\":[\"oak_planks\",\"glass_pane\",true],\"skip\":null}}]}";
        Task task = parseOk(raw).tasks().get(0);
        assertEquals(List.of(9, 6, 9), task.getParameter("dimensions"));
        assertEquals(Boolean.TRUE, task.getParameter("fast"));
        assertEquals(List.of("oak_planks", "glass_pane", true), task.getParameter("blocks"));
        assertFalse(task.getParameters().containsKey("skip"));
    }

    @Test
    void parsesParametersEncodedAsJsonString() {
        String raw = "{\"tasks\":[{\"action\":\"mine\",\"parameters\":\"{\\\"block\\\":\\\"diamond\\\",\\\"quantity\\\":4}\"}]}";
        Task task = parseOk(raw).tasks().get(0);
        assertEquals("diamond", task.getStringParameter("block"));
        assertEquals(4, task.getIntParameter("quantity", 0));
    }

    @Test
    void skipsTasksWithoutUsableActionAndReportsWarnings() {
        ResponseParserCore.ParseResult result = ResponseParserCore.parse(
            "{\"tasks\":[{\"action\":\"mine\"},{\"action\":\"\"},{\"parameters\":{}},{\"action\":42},\"oops\"]}");
        assertTrue(result.isSuccess());
        assertEquals(1, result.getPlan().tasks().size());
        assertEquals(4, result.getWarnings().size());
        assertTrue(result.getWarnings().stream().anyMatch(w -> w.contains("tasks[1]")));
    }

    @Test
    void missingOrWrongTaskContainerYieldsEmptyTasksAndWarning() {
        ResponseParserCore.ParseResult missing = ResponseParserCore.parse("{\"plan\":\"x\"}");
        assertTrue(missing.isSuccess());
        assertTrue(missing.getPlan().tasks().isEmpty());
        assertEquals(1, missing.getWarnings().size());

        ResponseParserCore.ParseResult wrongType = ResponseParserCore.parse("{\"tasks\":\"mine iron\"}");
        assertTrue(wrongType.isSuccess());
        assertTrue(wrongType.getPlan().tasks().isEmpty());
    }

    @Test
    void nonObjectParametersAreIgnoredWithWarning() {
        ResponseParserCore.ParseResult result = ResponseParserCore.parse(
            "{\"tasks\":[{\"action\":\"mine\",\"parameters\":[1,2]},{\"action\":\"build\",\"parameters\":{\"x\":{\"nested\":1}}}]}");
        assertEquals(2, result.getPlan().tasks().size());
        assertTrue(result.getPlan().tasks().get(0).getParameters().isEmpty());
        assertTrue(result.getPlan().tasks().get(1).getParameters().isEmpty());
        assertEquals(2, result.getWarnings().size());
    }

    @Test
    void nullParametersAreTreatedAsAbsent() {
        ResponseParserCore.ParseResult result = ResponseParserCore.parse(
            "{\"tasks\":[{\"action\":\"follow\",\"parameters\":null}]}");
        assertTrue(result.isSuccess());
        assertTrue(result.getPlan().tasks().get(0).getParameters().isEmpty());
        assertTrue(result.getWarnings().isEmpty());
    }

    @Test
    void capsTheNumberOfTasks() {
        StringBuilder builder = new StringBuilder("{\"tasks\":[");
        for (int i = 0; i < ResponseParserCore.MAX_TASKS + 5; i++) {
            if (i > 0) builder.append(',');
            builder.append("{\"action\":\"mine\"}");
        }
        builder.append("]}");
        ResponseParserCore.ParseResult result = ResponseParserCore.parse(builder.toString());
        assertTrue(result.isSuccess());
        assertEquals(ResponseParserCore.MAX_TASKS, result.getPlan().tasks().size());
        assertTrue(result.getWarnings().stream().anyMatch(w -> w.contains("ignored")));
    }

    @Test
    void rejectsNullBlankOversizedAndNonJsonResponses() {
        assertFalse(ResponseParserCore.parse(null).isSuccess());
        assertFalse(ResponseParserCore.parse("   ").isSuccess());
        assertFalse(ResponseParserCore.parse("I cannot help with that").isSuccess());
        assertFalse(ResponseParserCore.parse("[{\"action\":\"mine\"}]").isSuccess());

        String tooLarge = "{\"plan\":\"" + "x".repeat(ResponseParserCore.MAX_RESPONSE_CHARS) + "\"}";
        ResponseParserCore.ParseResult result = ResponseParserCore.parse(tooLarge);
        assertFalse(result.isSuccess());
        assertTrue(result.getError().contains("too large"));
    }

    @Test
    void errorAndWarningsDoNotEchoResponseContent() {
        String secret = "private-player-text-12345";
        ResponseParserCore.ParseResult broken = ResponseParserCore.parse("{\"plan\":\"" + secret);
        assertFalse(broken.isSuccess());
        assertFalse(broken.getError().contains(secret));
        assertNull(broken.getPlan());

        ResponseParserCore.ParseResult withBadTask = ResponseParserCore.parse(
            "{\"tasks\":[{\"action\":\"mine\",\"parameters\":{\"nested\":{\"value\":\"" + secret + "\"}}}]}");
        assertTrue(withBadTask.isSuccess());
        assertTrue(withBadTask.getWarnings().stream().noneMatch(w -> w.contains(secret)));
    }

    @Test
    void absentOptionalTextFieldsBecomeEmptyStrings() {
        ResponseParserCore.ParsedPlan plan = parseOk("{\"tasks\":[]}");
        assertEquals("", plan.reasoning());
        assertEquals("", plan.plan());
        assertTrue(plan.tasks().isEmpty());
    }

    @Test
    void taskListIsImmutable() {
        ResponseParserCore.ParsedPlan plan = parseOk("{\"tasks\":[{\"action\":\"mine\"}]}");
        org.junit.jupiter.api.Assertions.assertThrows(UnsupportedOperationException.class,
            () -> plan.tasks().add(new Task("build", java.util.Map.of())));
    }

    @Test
    void parsedPlanPreservesTaskOrder() {
        ResponseParserCore.ParsedPlan plan = parseOk(
            "{\"tasks\":[{\"action\":\"pathfind\"},{\"action\":\"mine\"},{\"action\":\"build\"}]}");
        assertEquals(List.of("pathfind", "mine", "build"), plan.tasks().stream().map(Task::getAction).toList());
    }
}
