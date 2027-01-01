package com.steve.ai.ai;

import com.steve.ai.action.Task;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TaskValidatorTest {

    private static Task task(String action, Map<String, Object> parameters) {
        return new Task(action, parameters);
    }

    private static boolean valid(String action, Map<String, Object> parameters) {
        return TaskValidator.isValid(task(action, parameters));
    }

    @Test
    void acceptsValidTasksForEverySupportedAction() {
        assertTrue(valid("pathfind", Map.of("x", 10, "y", 64, "z", -20)));
        assertTrue(valid("mine", Map.of("block", "iron", "quantity", 8)));
        assertTrue(valid("place", Map.of("block", "oak_planks", "x", 0, "y", 70, "z", 0)));
        assertTrue(valid("craft", Map.of("item", "iron_pickaxe", "quantity", 1)));
        assertTrue(valid("attack", Map.of("target", "hostile")));
        assertTrue(valid("follow", Map.of("player", "USE_NEARBY_PLAYER_NAME")));
        assertTrue(valid("gather", Map.of("resource", "wood", "quantity", 16)));
        assertTrue(valid("build", Map.of(
            "structure", "house",
            "blocks", List.of("oak_planks", "cobblestone", "glass_pane"),
            "dimensions", List.of(9, 6, 9))));
    }

    @Test
    void rejectsNullTask() {
        assertFalse(TaskValidator.isValid(null));
        assertEquals(List.of("task is null"), TaskValidator.problems(null));
    }

    @Test
    void rejectsUnknownActionWithoutEchoingItsName() {
        Task task = task("share_secret_in_chat", Map.of());
        List<String> problems = TaskValidator.problems(task);
        assertEquals(List.of("unknown action"), problems);
        assertFalse(problems.get(0).contains("share_secret"));
    }

    @Test
    void actionMatchingIsCaseInsensitive() {
        assertTrue(valid("MiNe", Map.of("block", "iron", "quantity", 4)));
    }

    @Test
    void rejectsMissingAndBlankTextParameters() {
        assertFalse(valid("mine", Map.of("quantity", 4)));
        assertFalse(valid("mine", Map.of("block", "   ", "quantity", 4)));
        assertFalse(valid("attack", Map.of("target", "")));
        assertFalse(valid("follow", Map.of()));
    }

    @Test
    void rejectsOverlongTextParameters() {
        String longName = "x".repeat(TaskValidator.MAX_TEXT_LENGTH + 1);
        assertFalse(valid("attack", Map.of("target", longName)));
        assertFalse(valid("mine", Map.of("block", longName, "quantity", 4)));
    }

    @Test
    void validatesQuantityTypesAndBounds() {
        assertTrue(valid("mine", Map.of("block", "iron", "quantity", "8")));
        assertFalse(valid("mine", Map.of("block", "iron", "quantity", 0)));
        assertFalse(valid("mine", Map.of("block", "iron", "quantity", -1)));
        assertFalse(valid("mine", Map.of("block", "iron", "quantity", TaskValidator.MAX_MINE_QUANTITY + 1)));
        assertFalse(valid("mine", Map.of("block", "iron", "quantity", 1.5)));
        assertFalse(valid("mine", Map.of("block", "iron", "quantity", "many")));
        assertFalse(valid("mine", Map.of("block", "iron", "quantity", true)));
        assertFalse(valid("mine", Map.of("block", "iron")));
    }

    @Test
    void acceptsBoundaryQuantities() {
        assertTrue(valid("mine", Map.of("block", "iron", "quantity", 1)));
        assertTrue(valid("mine", Map.of("block", "iron", "quantity", TaskValidator.MAX_MINE_QUANTITY)));
        assertTrue(valid("gather", Map.of("resource", "stone", "quantity", TaskValidator.MAX_GATHER_QUANTITY)));
    }

    @Test
    void validatesPathfindCoordinates() {
        assertFalse(valid("pathfind", Map.of("x", 0, "y", 64)));
        assertFalse(valid("pathfind", Map.of("x", 0, "y", 64, "z", 1.5)));
        assertFalse(valid("pathfind", Map.of("x", 0, "y", TaskValidator.MIN_WORLD_Y - 1, "z", 0)));
        assertFalse(valid("pathfind", Map.of("x", 0, "y", TaskValidator.MAX_WORLD_Y + 1, "z", 0)));
        assertFalse(valid("pathfind", Map.of("x", TaskValidator.MAX_PATHFIND_COORDINATE + 1, "y", 64, "z", 0)));
        assertFalse(valid("pathfind", Map.of("x", 0, "y", 64, "z", -TaskValidator.MAX_PATHFIND_COORDINATE - 1)));
        assertTrue(valid("pathfind", Map.of("x", -TaskValidator.MAX_PATHFIND_COORDINATE, "y", TaskValidator.MIN_WORLD_Y, "z", TaskValidator.MAX_PATHFIND_COORDINATE)));
        assertTrue(valid("pathfind", Map.of("x", 0, "y", TaskValidator.MAX_WORLD_Y, "z", 0)));
    }

    @Test
    void placeValidatesBlockAndCoordinates() {
        assertFalse(valid("place", Map.of("x", 0, "y", 64, "z", 0)));
        assertFalse(valid("place", Map.of("block", "stone", "x", 0, "y", 64)));
        assertTrue(valid("place", Map.of("block", "stone", "x", "0", "y", "64", "z", "0")));
    }

    @Test
    void buildRequiresStructureName() {
        assertFalse(valid("build", Map.of()));
        assertFalse(valid("build", Map.of("structure", " ")));
        assertTrue(valid("build", Map.of("structure", "house")));
    }

    @Test
    void buildRejectsUnsafeOrMalformedStructureNames() {
        assertFalse(valid("build", Map.of("structure", "../secret")));
        assertFalse(valid("build", Map.of("structure", "house!")));
        assertFalse(valid("build", Map.of("structure", "house/../../x")));
        assertFalse(valid("build", Map.of("structure", "C:house")));
        assertFalse(valid("build", Map.of("structure", "house\\secret")));
        assertTrue(valid("build", Map.of("structure", "OldHouse")));
        assertTrue(valid("build", Map.of("structure", " old   house ")));
    }

    @Test
    void buildAcceptsMissingOptionalMaterialListAndDimensions() {
        // BuildStructureAction has defaults for both, so their absence is not a schema error.
        assertTrue(valid("build", Map.of("structure", "house")));
        assertTrue(valid("build", Map.of("structure", "house", "blocks", List.of("oak_planks"))));
        assertTrue(valid("build", Map.of("structure", "house", "dimensions", List.of(9, 6, 9))));
    }

    @Test
    void buildDimensionsMustBeThreeIntegersWithinLimits() {
        assertFalse(valid("build", Map.of("structure", "house", "dimensions", List.of(9, 6))));
        assertFalse(valid("build", Map.of("structure", "house", "dimensions", "9x6x9")));
        assertFalse(valid("build", Map.of("structure", "house", "dimensions", List.of(9, 6, "wide"))));
        assertFalse(valid("build", Map.of("structure", "house", "dimensions", List.of(0, 6, 9))));
        assertFalse(valid("build", Map.of("structure", "house", "dimensions", List.of(9, -1, 9))));
        assertFalse(valid("build", Map.of("structure", "house", "dimensions", List.of(TaskValidator.MAX_BUILD_WIDTH + 1, 6, 9))));
        assertFalse(valid("build", Map.of("structure", "house", "dimensions", List.of(9, TaskValidator.MAX_BUILD_HEIGHT + 1, 9))));
        assertTrue(valid("build", Map.of("structure", "house", "dimensions", List.of(9.0, 6.0, 9.0))));
        assertTrue(valid("build", Map.of("structure", "house", "dimensions", List.of("9", 6, 9))));
    }

    @Test
    void buildRejectsExcessiveVolume() {
        // 48 x 64 x 48 = 147456 blocks, above the 50000 plan limit.
        assertFalse(valid("build", Map.of("structure", "box", "dimensions", List.of(48, 64, 48))));
        // 48 x 20 x 48 = 46080 blocks, within the limit.
        assertTrue(valid("build", Map.of("structure", "box", "dimensions", List.of(48, 20, 48))));
    }

    @Test
    void towerRequiresSquareFootprint() {
        assertTrue(valid("build", Map.of("structure", "tower", "dimensions", List.of(6, 16, 6))));
        assertFalse(valid("build", Map.of("structure", "tower", "dimensions", List.of(6, 16, 8))));
        assertFalse(valid("build", Map.of("structure", " Tower ", "dimensions", List.of(6, 16, 8))));
    }

    @Test
    void buildMaterialListMustContainUsableNames() {
        assertFalse(valid("build", Map.of("structure", "house", "blocks", "oak_planks")));
        assertFalse(valid("build", Map.of("structure", "house", "blocks", List.of())));
        assertFalse(valid("build", Map.of("structure", "house", "blocks", List.of("", "  "))));
        assertFalse(valid("build", Map.of("structure", "house", "blocks", List.of(42, false))));
        assertTrue(valid("build", Map.of("structure", "house", "blocks", List.of("oak_planks", "x".repeat(TaskValidator.MAX_TEXT_LENGTH + 1)))));
    }

    @Test
    void filterValidPreservesOrderAndSkipsInvalidEntries() {
        Task validFirst = task("mine", Map.of("block", "iron", "quantity", 4));
        Task invalid = task("mine", Map.of("block", "iron", "quantity", 9999));
        Task validSecond = task("follow", Map.of("player", "Alex"));
        List<Task> input = new ArrayList<>(Arrays.asList(validFirst, null, invalid, validSecond));

        List<Task> filtered = TaskValidator.filterValid(input);
        assertEquals(List.of(validFirst, validSecond), filtered);
        assertThrows(UnsupportedOperationException.class, () -> filtered.add(validSecond));
    }

    @Test
    void filterValidHandlesNullAndEmptyInput() {
        assertEquals(List.of(), TaskValidator.filterValid(null));
        assertEquals(List.of(), TaskValidator.filterValid(List.of()));
    }

    @Test
    void problemsNeverEchoParameterValues() {
        Task task = task("mine", Map.of("block", "secret_value_12345", "quantity", 4, "extra", "hidden"));
        assertTrue(TaskValidator.problems(task).isEmpty());

        Task bad = task("mine", Map.of("block", " ", "quantity", 0));
        assertTrue(TaskValidator.problems(bad).stream().noneMatch(p -> p.contains("secret")));
    }
}
