package com.steve.ai.ai;

import java.util.ArrayList;
import java.util.List;

/**
 * Startup diagnostics for the AI-related configuration.
 *
 * <p>Problems are reported as actionable, content-free warning strings (never
 * including the API key) so the mod can tell the player why requests will be
 * skipped or why a fallback model will be used before anything is sent.</p>
 */
public final class ConfigDiagnostics {
    private ConfigDiagnostics() {
    }

    /**
     * @param configuredProvider raw {@code [ai] provider} value
     * @param apiKey raw shared API key
     * @param openAiModel raw {@code [openai] model}
     * @param groqModel raw {@code [ai] groqModel}
     * @param geminiModel raw {@code [ai] geminiModel}
     * @return immutable list of warnings; empty when the selected provider is usable as configured
     */
    public static List<String> check(String configuredProvider, String apiKey,
                                     String openAiModel, String groqModel, String geminiModel) {
        List<String> warnings = new ArrayList<>();

        String provider = ProviderRules.normalize(configuredProvider);
        if (!ProviderRules.isKnown(configuredProvider)) {
            warnings.add("unknown AI provider configured; Groq will be used");
        }

        ApiKeyRules.problem(apiKey).ifPresent(reason ->
            warnings.add("API key: " + reason + "; AI requests will be skipped"));

        String selectedModel = switch (provider) {
            case "openai" -> openAiModel;
            case "gemini" -> geminiModel;
            default -> groqModel;
        };
        if (!ModelRules.isValid(ModelRules.orDefault(selectedModel, ""))) {
            warnings.add("configured " + provider + " model is invalid; the provider default will be used");
        }

        return List.copyOf(warnings);
    }
}
