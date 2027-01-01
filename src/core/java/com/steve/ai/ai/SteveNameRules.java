package com.steve.ai.ai;

import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Validation and safe quoting for Steve agent names.
 *
 * <p>Names travel through Brigadier string arguments, chat formatting and the
 * GUI's target router. Letters (any script), digits, spaces, underscores and
 * hyphens are accepted; quotes, backslashes, commas, control characters and
 * section signs are rejected because they break argument parsing or chat
 * formatting.</p>
 */
public final class SteveNameRules {
    public static final int MAX_LENGTH = 32;
    private static final Pattern ALLOWED = Pattern.compile("[\\p{L}\\p{N} _-]+");
    private static final Pattern NEEDS_NO_QUOTES = Pattern.compile("[\\p{L}\\p{N}_-]+");

    private SteveNameRules() {
    }

    public static boolean isValid(String name) {
        return problem(name).isEmpty();
    }

    /**
     * Returns a user-facing reason when the name is unusable, otherwise empty.
     * The reason never echoes the rejected name.
     */
    public static Optional<String> problem(String name) {
        if (name == null || name.isEmpty()) {
            return Optional.of("name must not be empty");
        }
        if (name.length() > MAX_LENGTH) {
            return Optional.of("name must be at most " + MAX_LENGTH + " characters");
        }
        if (!name.equals(name.strip())) {
            return Optional.of("name must not start or end with whitespace");
        }
        if (!ALLOWED.matcher(name).matches()) {
            return Optional.of("name may only contain letters, digits, spaces, '_' and '-'");
        }
        return Optional.empty();
    }

    /**
     * Trims a user-entered name. Never returns null.
     */
    public static String normalize(String name) {
        return name == null ? "" : name.strip();
    }

    /**
     * Quotes a Brigadier string argument only when it is not a simple word.
     * Quotes and backslashes are escaped for legacy names that bypassed
     * validation.
     */
    public static String quote(String name) {
        if (name == null) {
            return "\"\"";
        }
        if (!name.isEmpty() && NEEDS_NO_QUOTES.matcher(name).matches()) {
            return name;
        }
        String escaped = name.replace("\\", "\\\\").replace("\"", "\\\"");
        return "\"" + escaped + "\"";
    }
}
