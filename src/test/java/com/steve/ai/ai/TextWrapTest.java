package com.steve.ai.ai;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.function.ToIntFunction;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TextWrapTest {

    private static final ToIntFunction<String> LENGTH = String::length;

    @Test
    void nullAndBlankTextYieldOneEmptyLine() {
        assertEquals(List.of(""), TextWrap.wrap(null, 10, LENGTH, 3));
        assertEquals(List.of(""), TextWrap.wrap("", 10, LENGTH, 3));
        assertEquals(List.of(""), TextWrap.wrap("  \n\t ", 10, LENGTH, 3));
    }

    @Test
    void textThatFitsStaysOnOneLine() {
        assertEquals(List.of("the quick brown fox"),
            TextWrap.wrap("the quick brown fox", 100, LENGTH, 3));
    }

    @Test
    void wrapsAtWordBoundariesGreedily() {
        assertEquals(List.of("the quick", "brown fox", "jumps"),
            TextWrap.wrap("the quick brown fox jumps", 10, LENGTH, 10));
    }

    @Test
    void collapsesWhitespaceAndNewlines() {
        assertEquals(List.of("mine iron", "ore"),
            TextWrap.wrap("  mine\n\niron\tore  ", 10, LENGTH, 10));
    }

    @Test
    void hardSplitsAWordThatIsWiderThanTheLine() {
        assertEquals(List.of("abcde", "fghij", "kl"),
            TextWrap.wrap("abcdefghijkl", 5, LENGTH, 10));
    }

    @Test
    void mixesWholeWordsAndHardSplitChunks() {
        assertEquals(List.of("go", "abcd", "efgh"),
            TextWrap.wrap("go abcdefgh", 4, LENGTH, 10));
    }

    @Test
    void boundsTheLineCountWithAnEllipsis() {
        List<String> lines = TextWrap.wrap("one two three four", 7, LENGTH, 2);
        assertEquals(List.of("one two", "thre..."), lines);
        for (String line : lines) {
            assertTrue(line.length() <= 7);
        }
    }

    @Test
    void maxLinesOfOneKeepsTheEllipsisLineWithinWidth() {
        List<String> lines = TextWrap.wrap("one two three four", 9, LENGTH, 1);
        assertEquals(1, lines.size());
        assertTrue(lines.get(0).length() <= 9);
        assertTrue(lines.get(0).endsWith("..."));
    }

    @Test
    void hardSplitRespectsMaxLines() {
        List<String> lines = TextWrap.wrap("abcdefghijklmnopqrst", 5, LENGTH, 2);
        assertEquals(2, lines.size());
        assertEquals("abcde", lines.get(0));
        assertTrue(lines.get(1).length() <= 5);
        assertTrue(lines.get(1).endsWith("..."));
    }

    @Test
    void unicodeCodePointsAreNotSplitInTheMiddle() {
        ToIntFunction<String> codePoints = value -> value.codePointCount(0, value.length());
        assertEquals(List.of("\uD83D\uDE00\uD83D\uDE00", "\uD83D\uDE00"),
            TextWrap.wrap("\uD83D\uDE00\uD83D\uDE00\uD83D\uDE00", 2, codePoints, 3));
        assertEquals(List.of("привет", "мир"),
            TextWrap.wrap("привет мир", 6, LENGTH, 3));
    }

    @Test
    void rejectsInvalidArguments() {
        assertThrows(IllegalArgumentException.class, () -> TextWrap.wrap("x", 10, null, 1));
        assertThrows(IllegalArgumentException.class, () -> TextWrap.wrap("x", 0, LENGTH, 1));
        assertThrows(IllegalArgumentException.class, () -> TextWrap.wrap("x", -3, LENGTH, 1));
        assertThrows(IllegalArgumentException.class, () -> TextWrap.wrap("x", 10, LENGTH, 0));
    }

    @Test
    void resultIsImmutable() {
        List<String> lines = TextWrap.wrap("one two", 3, LENGTH, 5);
        assertThrows(UnsupportedOperationException.class, () -> lines.add("three"));
    }

    @Test
    void lineCountNeverExceedsTheLimit() {
        String text = "word ".repeat(100);
        for (int maxLines = 1; maxLines <= 5; maxLines++) {
            List<String> lines = TextWrap.wrap(text, 20, LENGTH, maxLines);
            assertTrue(lines.size() <= maxLines, "maxLines=" + maxLines);
            for (String line : lines) {
                assertTrue(line.length() <= 20, "line too wide: " + line);
            }
        }
    }
}
