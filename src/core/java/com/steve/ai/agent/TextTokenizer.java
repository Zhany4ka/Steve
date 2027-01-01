package com.steve.ai.agent;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Splits text into lower-case word tokens for lexical memory embeddings.
 *
 * <p>Tokenization is Unicode-aware (letters and digits are kept), bounded in
 * token count and token length, and independent of the default locale.</p>
 */
public final class TextTokenizer {
    public static final int MAX_TOKENS = 512;
    public static final int MAX_TOKEN_LENGTH = 64;

    /** Very common English words that carry little signal for memory search. */
    private static final Set<String> STOP_WORDS = Set.of(
        "a", "an", "and", "are", "as", "at", "be", "but", "by", "can", "do", "for", "from",
        "has", "have", "i", "in", "is", "it", "its", "me", "my", "of", "on", "or", "our",
        "please", "some", "that", "the", "their", "them", "then", "there", "these", "this",
        "to", "was", "we", "were", "what", "when", "where", "which", "who", "will", "with",
        "you", "your"
    );

    private TextTokenizer() {
    }

    /**
     * Returns lower-case word tokens in encounter order. Null or blank text yields
     * an empty list. At most {@link #MAX_TOKENS} tokens of {@link #MAX_TOKEN_LENGTH}
     * characters each are produced.
     */
    public static List<String> tokenize(String text) {
        if (text == null || text.isBlank()) {
            return List.of();
        }
        List<String> tokens = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        int index = 0;
        while (index < text.length() && tokens.size() < MAX_TOKENS) {
            int codePoint = text.codePointAt(index);
            index += Character.charCount(codePoint);
            if (Character.isLetterOrDigit(codePoint)) {
                if (current.length() < MAX_TOKEN_LENGTH) {
                    current.appendCodePoint(Character.toLowerCase(codePoint));
                }
            } else if (current.length() > 0) {
                tokens.add(current.toString());
                current.setLength(0);
            }
        }
        if (current.length() > 0 && tokens.size() < MAX_TOKENS) {
            tokens.add(current.toString());
        }
        return List.copyOf(tokens);
    }

    /**
     * Tokenizes and drops common stop words. Useful for embedding text that mixes
     * instructions with connective English words.
     */
    public static List<String> contentTokens(String text) {
        List<String> tokens = tokenize(text);
        if (tokens.isEmpty()) {
            return List.of();
        }
        List<String> result = new ArrayList<>(tokens.size());
        for (String token : tokens) {
            if (!STOP_WORDS.contains(token)) {
                result.add(token);
            }
        }
        return List.copyOf(result);
    }

    /**
     * Returns adjacent token pairs joined by a NUL separator, preserving order.
     */
    public static List<String> bigrams(List<String> tokens) {
        if (tokens == null || tokens.size() < 2) {
            return List.of();
        }
        List<String> result = new ArrayList<>(tokens.size() - 1);
        for (int i = 0; i + 1 < tokens.size(); i++) {
            result.add(tokens.get(i) + "\u0000" + tokens.get(i + 1));
        }
        return List.copyOf(result);
    }

    public static boolean isStopWord(String token) {
        return token != null && STOP_WORDS.contains(token.toLowerCase(Locale.ROOT));
    }
}
