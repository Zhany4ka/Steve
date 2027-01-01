package com.steve.ai.ai;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Finds plausible JSON object payloads inside free-form model output.
 *
 * <p>Declared model responses should be bare JSON, but providers sometimes wrap
 * them in markdown fences or prepend a sentence. The extractor only finds
 * candidates; it does not decide whether a candidate is valid JSON. Callers
 * should try candidates in order until one parses.</p>
 */
public final class JsonObjectExtractor {
    private static final int MAX_CANDIDATES = 16;

    private JsonObjectExtractor() {
    }

    /**
     * Returns candidate JSON object substrings, best first.
     */
    public static List<String> candidates(String raw) {
        if (raw == null) {
            return List.of();
        }
        String text = stripBom(raw).strip();
        if (text.isEmpty()) {
            return List.of();
        }

        Set<String> result = new LinkedHashSet<>();

        // A single fenced block wrapped around the whole answer is the common case.
        String fencedWhole = stripWholeFence(text);
        addIfObject(result, fencedWhole);
        for (String block : fencedBlocks(text)) {
            addIfObject(result, block);
        }

        // Scanning an unrelated top-level array for objects would misread it as a plan.
        if (!text.startsWith("[")) {
            for (int i = 0; i < text.length() && result.size() < MAX_CANDIDATES; i++) {
                if (text.charAt(i) != '{') {
                    continue;
                }
                String object = balancedObjectAt(text, i);
                if (object != null) {
                    addIfObject(result, object);
                }
            }
        }

        return new ArrayList<>(result);
    }

    /**
     * Returns the first candidate object, or {@code null} when none can be found.
     */
    public static String extractFirst(String raw) {
        List<String> candidates = candidates(raw);
        return candidates.isEmpty() ? null : candidates.get(0);
    }

    private static void addIfObject(Set<String> target, String candidate) {
        if (candidate == null) {
            return;
        }
        String trimmed = candidate.strip();
        if (!trimmed.isEmpty() && trimmed.charAt(0) == '{' && trimmed.charAt(trimmed.length() - 1) == '}'
                && target.size() < MAX_CANDIDATES) {
            target.add(trimmed);
        }
    }

    private static String stripBom(String text) {
        return !text.isEmpty() && text.charAt(0) == '\uFEFF' ? text.substring(1) : text;
    }

    private static String stripWholeFence(String text) {
        List<String> blocks = fencedBlocks(text);
        if (blocks.isEmpty()) {
            return text;
        }
        // Only when the fence encloses essentially the whole answer.
        String inner = blocks.get(0).strip();
        if (text.contains("```") && inner.length() >= text.length() - 32) {
            return inner;
        }
        return null;
    }

    /**
     * Returns the contents of every line-delimited markdown code fence.
     */
    static List<String> fencedBlocks(String text) {
        List<String> blocks = new ArrayList<>();
        String[] lines = text.split("\\R", -1);
        StringBuilder current = null;
        for (String line : lines) {
            String stripped = line.strip();
            if (stripped.startsWith("```")) {
                if (current == null) {
                    current = new StringBuilder();
                } else {
                    blocks.add(current.toString().strip());
                    current = null;
                }
                continue;
            }
            if (current != null) {
                if (current.length() > 0) {
                    current.append('\n');
                }
                current.append(line);
            }
        }
        if (current != null && current.length() > 0) {
            // Tolerate an unterminated fence: the body may still contain the answer.
            blocks.add(current.toString().strip());
        }
        return blocks;
    }

    /**
     * Returns the balanced object starting at {@code start}, respecting strings and escapes.
     */
    static String balancedObjectAt(String text, int start) {
        if (start < 0 || start >= text.length() || text.charAt(start) != '{') {
            return null;
        }
        int depth = 0;
        boolean inString = false;
        boolean escaped = false;
        for (int i = start; i < text.length(); i++) {
            char c = text.charAt(i);
            if (inString) {
                if (escaped) {
                    escaped = false;
                } else if (c == '\\') {
                    escaped = true;
                } else if (c == '"') {
                    inString = false;
                }
                continue;
            }
            if (c == '"') {
                inString = true;
            } else if (c == '{') {
                depth++;
            } else if (c == '}') {
                depth--;
                if (depth == 0) {
                    return text.substring(start, i + 1);
                }
            }
        }
        return null;
    }
}
