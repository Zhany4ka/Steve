package com.steve.ai.ai;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Validation for the single API key shared by all providers.
 *
 * <p>The configure example ships with an obvious placeholder value. Sending
 * that value to a provider only produces a confusing 401, so it is rejected
 * locally. Reasons never include the key itself.</p>
 */
public final class ApiKeyRules {
    public static final int MIN_KEY_LENGTH = 8;

    private static final List<String> PLACEHOLDER_MARKERS = List.of(
        "your-", "your_", "api-key-here", "api_key_here", "placeholder", "changeme", "change-me", "replace-me"
    );

    private ApiKeyRules() {
    }

    /**
     * Trims surrounding whitespace, which is easy to pick up when pasting a key
     * into a TOML file. Never returns null.
     */
    public static String normalize(String rawKey) {
        return rawKey == null ? "" : rawKey.strip();
    }

    /**
     * Returns a user-facing reason when the key cannot be used, otherwise empty.
     */
    public static Optional<String> problem(String rawKey) {
        String key = normalize(rawKey);
        if (key.isEmpty()) {
            return Optional.of("API key is not configured");
        }
        if (key.length() < MIN_KEY_LENGTH) {
            return Optional.of("API key is too short");
        }
        for (int i = 0; i < key.length(); i++) {
            char c = key.charAt(i);
            if (Character.isWhitespace(c) || Character.isISOControl(c)) {
                return Optional.of("API key contains whitespace or control characters");
            }
        }
        String lower = key.toLowerCase(Locale.ROOT);
        for (String marker : PLACEHOLDER_MARKERS) {
            if (lower.contains(marker)) {
                return Optional.of("API key looks like an example placeholder");
            }
        }
        return Optional.empty();
    }

    public static boolean isUsable(String rawKey) {
        return problem(rawKey).isEmpty();
    }
}
