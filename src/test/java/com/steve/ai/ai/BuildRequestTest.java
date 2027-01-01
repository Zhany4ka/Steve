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

class BuildRequestTest {

    private static BuildRequest.Result request(Map<String, Object> parameters) {
        return BuildRequest.from(new Task("build", parameters));
    }

    private static BuildRequest.Parsed ok(Map<String, Object> parameters) {
        BuildRequest.Result result = request(parameters);
        assertTrue(result.isSuccess(), () -> "expected success but got: " + result.error());
        return result.request();
    }

    @Test
    void parsesExplicitStructureMaterialsAndDimensions() {
        BuildRequest.Parsed parsed = ok(Map.of(
            "structure", "house",
            "blocks", List.of("oak_planks", "cobblestone", "glass_pane"),
            "dimensions", List.of(9, 6, 9)));
        assertEquals("house", parsed.structure());
        assertEquals(List.of("oak_planks", "cobblestone", "glass_pane"), parsed.blocks());
        assertEquals(9, parsed.width());
        assertEquals(6, parsed.height());
        assertEquals(9, parsed.depth());
    }

    @Test
    void missingMaterialsFallBackToOakPlanks() {
        assertEquals(List.of("oak_planks"), ok(Map.of("structure", "house")).blocks());
        assertEquals(List.of("oak_planks"), ok(Map.of("structure", "house", "blocks", "stone")).blocks());
        assertEquals(List.of("oak_planks"), ok(Map.of("structure", "house", "blocks", List.of("", "  "))).blocks());
    }

    @Test
    void materialParameterIsUsedWhenBlocksAreAbsent() {
        assertEquals(List.of("stone"), ok(Map.of("structure", "house", "material", "stone")).blocks());
        BuildRequest.Parsed fallback = ok(Map.of("structure", "house", "material", "   "));
        assertEquals(List.of("oak_planks"), fallback.blocks());
    }

    @Test
    void materialEntriesAreTrimmedSkippedAndBounded() {
        List<Object> raw = new ArrayList<>(Arrays.asList(" oak_planks ", null, 42, " ", "cobblestone"));
        BuildRequest.Parsed parsed = ok(Map.of("structure", "house", "blocks", raw));
        assertEquals(List.of("oak_planks", "cobblestone"), parsed.blocks());

        List<String> many = new ArrayList<>();
        for (int i = 0; i < BuildRequest.MAX_MATERIALS + 10; i++) {
            many.add("block_" + i);
        }
        BuildRequest.Parsed bounded = ok(Map.of("structure", "house", "blocks", many));
        assertEquals(BuildRequest.MAX_MATERIALS, bounded.blocks().size());
        assertEquals("block_0", bounded.blocks().get(0));
    }

    @Test
    void structureNamesAreNormalizedAndValidated() {
        assertEquals("old house", ok(Map.of("structure", "  Old   House ")).structure());
        assertEquals("oldhouse", ok(Map.of("structure", "OldHouse")).structure());

        assertFalse(request(Map.of()).isSuccess());
        assertFalse(request(Map.of("structure", "   ")).isSuccess());
        assertFalse(request(Map.of("structure", "../secret")).isSuccess());
        assertFalse(request(Map.of("structure", "house!")).isSuccess());
        assertFalse(request(Map.of("structure", "a".repeat(StructureNameRules.MAX_NAME_LENGTH + 1))).isSuccess());
    }

    @Test
    void defaultDimensionsDependOnStructureType() {
        assertEquals(List.of(9, 6, 9), dims(ok(Map.of("structure", "house"))));
        assertEquals(List.of(9, 6, 9), dims(ok(Map.of("structure", "modern"))));
        assertEquals(List.of(14, 10, 14), dims(ok(Map.of("structure", "castle"))));
        assertEquals(List.of(6, 16, 6), dims(ok(Map.of("structure", "tower"))));
        assertEquals(List.of(12, 8, 14), dims(ok(Map.of("structure", "barn"))));
        assertEquals(List.of(12, 6, 1), dims(ok(Map.of("structure", "wall"))));
        assertEquals(List.of(9, 1, 9), dims(ok(Map.of("structure", "platform"))));
        assertEquals(List.of(5, 5, 5), dims(ok(Map.of("structure", "box"))));
        assertEquals(List.of(9, 6, 9), dims(ok(Map.of("structure", "unknown_custom"))));
    }

    private static List<Integer> dims(BuildRequest.Parsed parsed) {
        return List.of(parsed.width(), parsed.height(), parsed.depth());
    }

    @Test
    void defaultDimensionsTableIsDefensive() {
        int[] first = BuildRequest.defaultDimensions("castle");
        first[0] = 999;
        assertEquals(14, BuildRequest.defaultDimensions("castle")[0]);
        assertEquals(9, BuildRequest.defaultDimensions(null)[0]);
    }

    @Test
    void quotedAndIntegralNumericDimensionsAreAccepted() {
        BuildRequest.Parsed quoted = ok(Map.of("structure", "house", "dimensions", List.of(" 9 ", "6.0", 9L)));
        assertEquals(List.of(9, 6, 9), dims(quoted));
    }

    @Test
    void malformedDimensionsAreRejected() {
        assertFalse(request(Map.of("structure", "house", "dimensions", "9x6x9")).isSuccess());
        assertFalse(request(Map.of("structure", "house", "dimensions", List.of(9, 6))).isSuccess());
        assertFalse(request(Map.of("structure", "house", "dimensions", List.of(9, 6, "wide"))).isSuccess());
        assertFalse(request(Map.of("structure", "house", "dimensions", List.of(9, 6.5, 9))).isSuccess());
        assertFalse(request(Map.of("structure", "house", "dimensions", List.of(9, 6, true))).isSuccess());
        assertFalse(request(Map.of("structure", "house", "dimensions", List.of(9, 6, List.of(1)))).isSuccess());
    }

    @Test
    void dimensionsOutsideLimitsOrVolumeAreRejected() {
        assertFalse(request(Map.of("structure", "house", "dimensions", List.of(0, 6, 9))).isSuccess());
        assertFalse(request(Map.of("structure", "house", "dimensions", List.of(9, -1, 9))).isSuccess());
        assertFalse(request(Map.of("structure", "house", "dimensions", List.of(49, 6, 9))).isSuccess());
        assertFalse(request(Map.of("structure", "house", "dimensions", List.of(9, 65, 9))).isSuccess());
        assertFalse(request(Map.of("structure", "box", "dimensions", List.of(48, 64, 48))).isSuccess());
        assertTrue(request(Map.of("structure", "box", "dimensions", List.of(48, 20, 48))).isSuccess());
    }

    @Test
    void towerRequiresSquareFootprint() {
        assertFalse(request(Map.of("structure", "tower", "dimensions", List.of(6, 16, 8))).isSuccess());
        assertTrue(request(Map.of("structure", "tower", "dimensions", List.of(6, 16, 6))).isSuccess());
        assertTrue(request(Map.of("structure", "tower")).isSuccess());
    }

    @Test
    void explicitWidthHeightDepthAreUsedWhenDimensionsAreAbsent() {
        BuildRequest.Parsed parsed = ok(Map.of("structure", "house", "width", 12, "height", 8, "depth", 10));
        assertEquals(List.of(12, 8, 10), dims(parsed));

        BuildRequest.Parsed partial = ok(Map.of("structure", "house", "width", " 12 "));
        assertEquals(List.of(12, 6, 9), dims(partial));
    }

    @Test
    void explicitWidthHeightDepthMustBeIntegersWithinLimits() {
        assertFalse(request(Map.of("structure", "house", "width", "wide")).isSuccess());
        assertFalse(request(Map.of("structure", "house", "height", 1.5)).isSuccess());
        assertFalse(request(Map.of("structure", "house", "depth", true)).isSuccess());
        assertFalse(request(Map.of("structure", "house", "width", 0)).isSuccess());
        assertFalse(request(Map.of("structure", "house", "height", 100)).isSuccess());
    }

    @Test
    void explicitDimensionsTakePrecedenceOverWidthHeightDepth() {
        BuildRequest.Parsed parsed = ok(Map.of(
            "structure", "house", "dimensions", List.of(7, 5, 7), "width", 30, "height", 30, "depth", 30));
        assertEquals(List.of(7, 5, 7), dims(parsed));
    }

    @Test
    void nullTaskIsRejected() {
        BuildRequest.Result result = BuildRequest.from(null);
        assertFalse(result.isSuccess());
        assertEquals("task is null", result.error());
    }

    @Test
    void errorsNeverEchoStructureOrMaterialValues() {
        BuildRequest.Result result = request(Map.of("structure", "../private-secret"));
        assertFalse(result.isSuccess());
        assertFalse(result.error().contains("private-secret"));
    }

    @Test
    void parsedMaterialListIsImmutable() {
        BuildRequest.Parsed parsed = ok(Map.of("structure", "house", "blocks", List.of("stone")));
        assertThrows(UnsupportedOperationException.class, () -> parsed.blocks().add("dirt"));
    }
}
