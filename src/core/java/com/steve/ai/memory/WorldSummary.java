package com.steve.ai.memory;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * Deterministic formatting for the world facts injected into prompts.
 *
 * <p>Counts came from HashMap iteration order, so equal counts produced a
 * different "top blocks/entities" line between runs and between JVMs. This
 * helper sorts by count descending and then by name, filters unusable entries
 * and bounds the number of items.</p>
 */
public final class WorldSummary {
    public static final String NONE = "none";

    private WorldSummary() {
    }

    /**
     * Returns the names of the highest-count entries as a comma-separated list.
     */
    public static String topNames(Map<String, Integer> counts, int limit) {
        List<NamedCount> entries = sorted(counts, limit);
        if (entries.isEmpty()) {
            return NONE;
        }
        StringBuilder builder = new StringBuilder();
        for (NamedCount entry : entries) {
            if (builder.length() > 0) {
                builder.append(", ");
            }
            builder.append(entry.name);
        }
        return builder.toString();
    }

    /**
     * Returns entries as "count name" joined by commas.
     */
    public static String countedSummary(Map<String, Integer> counts, int limit) {
        List<NamedCount> entries = sorted(counts, limit);
        if (entries.isEmpty()) {
            return NONE;
        }
        StringBuilder builder = new StringBuilder();
        for (NamedCount entry : entries) {
            if (builder.length() > 0) {
                builder.append(", ");
            }
            builder.append(entry.count).append(' ').append(entry.name);
        }
        return builder.toString();
    }

    /**
     * Joins non-blank names in case-insensitive order, or returns "none".
     */
    public static String joinedNames(Collection<String> names) {
        if (names == null || names.isEmpty()) {
            return NONE;
        }
        List<String> cleaned = new ArrayList<>();
        for (String name : names) {
            if (name != null && !name.isBlank()) {
                cleaned.add(name.strip());
            }
        }
        if (cleaned.isEmpty()) {
            return NONE;
        }
        cleaned.sort(String.CASE_INSENSITIVE_ORDER);
        return String.join(", ", cleaned);
    }

    private static List<NamedCount> sorted(Map<String, Integer> counts, int limit) {
        if (counts == null || counts.isEmpty() || limit <= 0) {
            return List.of();
        }
        List<NamedCount> entries = new ArrayList<>();
        for (Map.Entry<String, Integer> entry : counts.entrySet()) {
            String name = entry.getKey();
            Integer count = entry.getValue();
            if (name == null || name.isBlank() || count == null || count <= 0) {
                continue;
            }
            entries.add(new NamedCount(name.strip(), count));
        }
        entries.sort(Comparator.comparingInt((NamedCount entry) -> entry.count).reversed()
            .thenComparing(entry -> entry.name, String.CASE_INSENSITIVE_ORDER)
            .thenComparing(entry -> entry.name));
        if (entries.size() > limit) {
            return List.copyOf(entries.subList(0, limit));
        }
        return List.copyOf(entries);
    }

    private record NamedCount(String name, int count) {
    }
}
