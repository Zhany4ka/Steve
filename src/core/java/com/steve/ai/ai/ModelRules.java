package com.steve.ai.ai;

/**
 * Sanity checks for model identifiers read from configuration.
 *
 * <p>Model names are placed into request bodies and, for Gemini, into the URL
 * path. Only characters used by real provider model identifiers are accepted;
 * anything else falls back to the provider's bundled default.</p>
 */
public final class ModelRules {
    public static final int MAX_MODEL_LENGTH = 128;

    private ModelRules() {
    }

    public static boolean isValid(String model) {
        if (model == null) {
            return false;
        }
        String candidate = model.strip();
        if (candidate.isEmpty() || candidate.length() > MAX_MODEL_LENGTH) {
            return false;
        }
        // Model names appear in URL paths, so never allow traversal segments.
        if (candidate.startsWith("/") || candidate.contains("..") || candidate.contains("//")) {
            return false;
        }
        for (int i = 0; i < candidate.length(); i++) {
            char c = candidate.charAt(i);
            boolean allowed = (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') || (c >= '0' && c <= '9')
                || c == '.' || c == '_' || c == '-' || c == ':' || c == '/' || c == '@';
            if (!allowed) {
                return false;
            }
        }
        return true;
    }

    /**
     * Returns the trimmed configured model or {@code fallback} when it is missing or malformed.
     */
    public static String orDefault(String configured, String fallback) {
        if (configured == null) {
            return fallback;
        }
        String candidate = configured.strip();
        return isValid(candidate) ? candidate : fallback;
    }
}
