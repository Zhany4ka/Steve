package com.steve.ai.ai;

import java.util.regex.Pattern;

/**
 * Removes credentials from text that is about to be logged.
 *
 * <p>Clients pass the configured key explicitly, and well-known token shapes
 * are masked even when the exact key is not known (for example when a provider
 * echoes a partially masked key in an error message).</p>
 */
public final class SecretRedactor {
    public static final String MASK = "***";

    private static final Pattern BEARER = Pattern.compile("(?i)Bearer\\s+[A-Za-z0-9._~+/=-]+");
    private static final Pattern KEY_QUERY = Pattern.compile("(?i)([?&](?:key|api_key|apikey)=)[^&\\s\"']+");
    private static final Pattern GOOGLE_KEY_HEADER = Pattern.compile("(?i)(x-goog-api-key\\s*[:=]\\s*)[^\\s,;\"']+");
    private static final Pattern COMMON_KEY_SHAPES = Pattern.compile(
        "(?<![A-Za-z0-9])(?:sk-|gsk_)[A-Za-z0-9_-]{8,}|(?<![A-Za-z0-9])AIza[0-9A-Za-z_-]{20,}");

    private SecretRedactor() {
    }

    /**
     * Replaces exact secrets (four or more characters) and common credential
     * patterns in {@code text}. A null text is returned unchanged.
     */
    public static String redact(String text, String... secrets) {
        if (text == null || text.isEmpty()) {
            return text;
        }
        String result = text;
        if (secrets != null) {
            for (String secret : secrets) {
                if (secret != null && secret.length() >= 4) {
                    result = result.replace(secret, MASK);
                }
            }
        }
        result = BEARER.matcher(result).replaceAll("Bearer " + MASK);
        result = KEY_QUERY.matcher(result).replaceAll("$1" + MASK);
        result = GOOGLE_KEY_HEADER.matcher(result).replaceAll("$1" + MASK);
        result = COMMON_KEY_SHAPES.matcher(result).replaceAll(MASK);
        return result;
    }

    public static String redact(String text) {
        return redact(text, new String[0]);
    }
}
