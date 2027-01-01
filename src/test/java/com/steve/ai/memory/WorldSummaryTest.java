package com.steve.ai.memory;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class WorldSummaryTest {

    private static Map<String, Integer> counts(Object... pairs) {
        Map<String, Integer> map = new LinkedHashMap<>();
        for (int i = 0; i + 1 < pairs.length; i += 2) {
            map.put((String) pairs[i], (Integer) pairs[i + 1]);
        }
        return map;
    }

    @Test
    void topNamesAreSortedByCountThenName() {
        Map<String, Integer> map = counts(
            "oak log", 2, "grass block", 5, "stone", 2, "dirt", 1);
        assertEquals("grass block, oak log, stone, dirt", WorldSummary.topNames(map, 5));
    }

    @Test
    void topNamesRespectTheLimit() {
        Map<String, Integer> map = counts("a", 3, "b", 2, "c", 1);
        assertEquals("a, b", WorldSummary.topNames(map, 2));
        assertEquals("a", WorldSummary.topNames(map, 1));
        assertEquals("none", WorldSummary.topNames(map, 0));
        assertEquals("none", WorldSummary.topNames(map, -1));
    }

    @Test
    void tiesAreBrokenCaseInsensitivelyAndDeterministically() {
        Map<String, Integer> firstOrder = counts("Beta", 2, "alpha", 2, "Gamma", 2);
        Map<String, Integer> secondOrder = counts("Gamma", 2, "Beta", 2, "alpha", 2);
        assertEquals("alpha, Beta, Gamma", WorldSummary.topNames(firstOrder, 5));
        assertEquals(WorldSummary.topNames(firstOrder, 5), WorldSummary.topNames(secondOrder, 5));
    }

    @Test
    void countedSummaryFormatsCountAndName() {
        Map<String, Integer> map = counts(
            "minecraft:zombie", 2, "minecraft:creeper", 1, "minecraft:skeleton", 2);
        assertEquals("2 minecraft:skeleton, 2 minecraft:zombie, 1 minecraft:creeper",
            WorldSummary.countedSummary(map, 5));
    }

    @Test
    void invalidEntriesAreFiltered() {
        Map<String, Integer> map = counts(
            null, 3, " ", 2, "zero", 0, "negative", -1, "valid", 1);
        map.put("null-count", null);
        assertEquals("valid", WorldSummary.topNames(map, 5));
        assertEquals("1 valid", WorldSummary.countedSummary(map, 5));
    }

    @Test
    void emptyAndNullMapsProduceNone() {
        assertEquals("none", WorldSummary.topNames(null, 5));
        assertEquals("none", WorldSummary.topNames(Map.of(), 5));
        assertEquals("none", WorldSummary.countedSummary(null, 5));
        assertEquals("none", WorldSummary.countedSummary(Map.of(), 5));
    }

    @Test
    void countedSummaryOnlyUsesTopEntries() {
        Map<String, Integer> map = counts("a", 5, "b", 4, "c", 3);
        assertEquals("4 b, 3 c", WorldSummary.countedSummary(map, 3).replace("5 a, ", ""));
        assertEquals("5 a, 4 b", WorldSummary.countedSummary(map, 2));
    }

    @Test
    void joinedNamesFiltersBlanksSortsAndFallsBack() {
        assertEquals("alex, Bob", WorldSummary.joinedNames(java.util.Arrays.asList("Bob", " ", "alex", null)));
        assertEquals("none", WorldSummary.joinedNames(java.util.List.of()));
        assertEquals("none", WorldSummary.joinedNames(java.util.List.of("", "  ")));
        assertEquals("none", WorldSummary.joinedNames(null));
        assertEquals("Alex", WorldSummary.joinedNames(java.util.List.of(" Alex ")));
    }
}
