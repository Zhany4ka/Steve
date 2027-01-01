package com.steve.ai.ai;

import java.util.ArrayList;
import java.util.List;
import java.util.function.ToIntFunction;

/**
 * Word wrapping for the GUI chat panel.
 *
 * <p>The old client code truncated each message with an ellipsis and rendered
 * only one line. TextWrap returns all lines that fit a pixel width, breaks
 * overlong words by code point, and bounds the number of lines with a final
 * ellipsis. Width measurement is injected so the algorithm is testable without
 * a Minecraft font.</p>
 */
public final class TextWrap {
    public static final String ELLIPSIS = "...";

    private TextWrap() {
    }

    /**
     * @param text message text, may be null or blank
     * @param maxWidth positive width budget in the units returned by {@code widthOf}
     * @param widthOf measures the rendered width of a string
     * @param maxLines positive maximum number of lines
     * @return immutable list with at least one line
     */
    public static List<String> wrap(String text, int maxWidth, ToIntFunction<String> widthOf, int maxLines) {
        if (widthOf == null) {
            throw new IllegalArgumentException("widthOf must not be null");
        }
        if (maxWidth <= 0) {
            throw new IllegalArgumentException("maxWidth must be positive");
        }
        if (maxLines <= 0) {
            throw new IllegalArgumentException("maxLines must be positive");
        }
        if (text == null || text.isBlank()) {
            return List.of("");
        }

        String[] words = text.strip().split("\\s+");
        List<String> lines = new ArrayList<>();
        StringBuilder current = new StringBuilder();

        for (int index = 0; index < words.length; index++) {
            String word = words[index];
            String candidate = current.length() == 0 ? word : current + " " + word;
            if (widthOf.applyAsInt(candidate) <= maxWidth) {
                current.setLength(0);
                current.append(candidate);
                continue;
            }

            if (current.length() > 0) {
                lines.add(current.toString());
                current.setLength(0);
                if (lines.size() == maxLines) {
                    return truncateLast(lines, maxWidth, widthOf);
                }
                index--; // retry the same word on the fresh line
                continue;
            }

            // The word alone is wider than the line: hard-split it by code point.
            List<String> chunks = splitLongWord(word, maxWidth, widthOf);
            for (int chunkIndex = 0; chunkIndex < chunks.size(); chunkIndex++) {
                String chunk = chunks.get(chunkIndex);
                if (chunkIndex == chunks.size() - 1) {
                    current.append(chunk);
                } else {
                    lines.add(chunk);
                    if (lines.size() == maxLines) {
                        return truncateLast(lines, maxWidth, widthOf);
                    }
                }
            }
        }

        if (current.length() > 0) {
            lines.add(current.toString());
        }
        return lines.isEmpty() ? List.of("") : List.copyOf(lines);
    }

    private static List<String> splitLongWord(String word, int maxWidth, ToIntFunction<String> widthOf) {
        List<String> chunks = new ArrayList<>();
        StringBuilder chunk = new StringBuilder();
        int index = 0;
        while (index < word.length()) {
            int codePoint = word.codePointAt(index);
            String next = new String(Character.toChars(codePoint));
            if (chunk.length() > 0 && widthOf.applyAsInt(chunk + next) > maxWidth) {
                chunks.add(chunk.toString());
                chunk.setLength(0);
            }
            chunk.append(next);
            index += Character.charCount(codePoint);
        }
        if (chunk.length() > 0) {
            chunks.add(chunk.toString());
        }
        return chunks;
    }

    private static List<String> truncateLast(List<String> lines, int maxWidth, ToIntFunction<String> widthOf) {
        int lastIndex = lines.size() - 1;
        lines.set(lastIndex, ellipsize(lines.get(lastIndex), maxWidth, widthOf));
        return List.copyOf(lines);
    }

    private static String ellipsize(String line, int maxWidth, ToIntFunction<String> widthOf) {
        if (widthOf.applyAsInt(ELLIPSIS) > maxWidth) {
            // Degenerate width: no room for an ellipsis, so keep only what fits.
            return trimToWidth(line, maxWidth, widthOf, "");
        }
        return trimToWidth(line, maxWidth, widthOf, ELLIPSIS);
    }

    private static String trimToWidth(String line, int maxWidth, ToIntFunction<String> widthOf, String suffix) {
        String candidate = line;
        while (!candidate.isEmpty() && widthOf.applyAsInt(candidate + suffix) > maxWidth) {
            candidate = candidate.substring(0, candidate.offsetByCodePoints(candidate.length(), -1));
        }
        return candidate + suffix;
    }
}
