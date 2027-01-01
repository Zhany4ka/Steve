package com.steve.ai.agent;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TextTokenizerTest {

    @Test
    void tokenizesLowercasesAndSplitsOnPunctuation() {
        assertEquals(List.of("mine", "20", "iron", "ore"),
            TextTokenizer.tokenize("Mine 20 Iron Ore!"));
        assertEquals(List.of("follow", "alex"),
            TextTokenizer.tokenize("  follow,   ALEX!  "));
    }

    @Test
    void handlesNullAndBlankInput() {
        assertEquals(List.of(), TextTokenizer.tokenize(null));
        assertEquals(List.of(), TextTokenizer.tokenize(""));
        assertEquals(List.of(), TextTokenizer.tokenize(" \n\t "));
        assertEquals(List.of(), TextTokenizer.tokenize("!!! ---"));
    }

    @Test
    void keepsUnicodeLettersAndDigits() {
        assertEquals(List.of("привет", "мир"), TextTokenizer.tokenize("Привет, мир!"));
        assertEquals(List.of("naïve", "café", "42"), TextTokenizer.tokenize("Naïve café 42"));
        assertEquals(List.of("дом42"), TextTokenizer.tokenize("ДОМ42"));
    }

    @Test
    void capsTokenLength() {
        String longWord = "a".repeat(TextTokenizer.MAX_TOKEN_LENGTH + 20);
        List<String> tokens = TextTokenizer.tokenize(longWord + " tail");
        assertEquals(2, tokens.size());
        assertEquals(TextTokenizer.MAX_TOKEN_LENGTH, tokens.get(0).length());
        assertEquals("tail", tokens.get(1));
    }

    @Test
    void capsTokenCount() {
        StringBuilder builder = new StringBuilder();
        for (int i = 0; i < TextTokenizer.MAX_TOKENS + 50; i++) {
            builder.append("word").append(i).append(' ');
        }
        List<String> tokens = TextTokenizer.tokenize(builder.toString());
        assertEquals(TextTokenizer.MAX_TOKENS, tokens.size());
        assertEquals("word0", tokens.get(0));
    }

    @Test
    void tokenListIsImmutable() {
        List<String> tokens = TextTokenizer.tokenize("one two");
        assertThrows(UnsupportedOperationException.class, () -> tokens.add("three"));
    }

    @Test
    void contentTokensDropStopWords() {
        assertEquals(List.of("iron", "coal"),
            TextTokenizer.contentTokens("the iron and the coal"));
        assertEquals(List.of(), TextTokenizer.contentTokens("the and of to"));
        assertEquals(List.of(), TextTokenizer.contentTokens(null));
    }

    @Test
    void contentTokensKeepUsefulCommandWords() {
        assertEquals(List.of("build", "house"), TextTokenizer.contentTokens("build a house"));
        List<String> follow = TextTokenizer.contentTokens("follow me");
        assertEquals(List.of("follow"), follow);
    }

    @Test
    void recognisesStopWordsCaseInsensitively() {
        assertTrue(TextTokenizer.isStopWord("The"));
        assertTrue(TextTokenizer.isStopWord("and"));
        assertFalse(TextTokenizer.isStopWord("iron"));
        assertFalse(TextTokenizer.isStopWord(null));
    }

    @Test
    void bigramsJoinAdjacentTokens() {
        List<String> bigrams = TextTokenizer.bigrams(List.of("mine", "iron", "ore"));
        assertEquals(List.of("mine\u0000iron", "iron\u0000ore"), bigrams);
        assertEquals(List.of(), TextTokenizer.bigrams(List.of("single")));
        assertEquals(List.of(), TextTokenizer.bigrams(List.of()));
        assertEquals(List.of(), TextTokenizer.bigrams(null));
    }

    @Test
    void bigramsOfMutableInputAreSnapshot() {
        List<String> tokens = new ArrayList<>(List.of("a", "b", "c"));
        List<String> bigrams = TextTokenizer.bigrams(tokens);
        tokens.add("d");
        assertEquals(2, bigrams.size());
    }
}
