package com.steve.ai.ai;

import java.util.Locale;
import java.util.Set;

/**
 * Normalization rules for the configured AI provider.
 *
 * <p>Config values are user input: they may contain stray whitespace, upper
 * case letters or a provider name this version does not know. Everything is
 * normalized to a bundled provider so the request path has a single fallback
 * target.</p>
 */
public final class ProviderRules {
    public static final String DEFAULT_PROVIDER = "groq";
    public static final Set<String> KNOWN_PROVIDERS = Set.of("groq", "openai", "gemini");

    private ProviderRules() {
    }

    /**
     * Returns the lower-case provider name, or {@link #DEFAULT_PROVIDER} when the
     * configured value is null, blank or unknown.
     */
    public static String normalize(String configured) {
        if (configured == null) {
            return DEFAULT_PROVIDER;
        }
        String candidate = configured.trim().toLowerCase(Locale.ROOT);
        return KNOWN_PROVIDERS.contains(candidate) ? candidate : DEFAULT_PROVIDER;
    }

    public static boolean isKnown(String configured) {
        if (configured == null) {
            return false;
        }
        return KNOWN_PROVIDERS.contains(configured.trim().toLowerCase(Locale.ROOT));
    }

    /**
     * Whether a failed request for this provider should be retried through Groq.
     * The default provider is already Groq, so retrying would duplicate the call.
     */
    public static boolean shouldFallBackToDefault(String provider) {
        return !DEFAULT_PROVIDER.equals(normalize(provider));
    }
}
