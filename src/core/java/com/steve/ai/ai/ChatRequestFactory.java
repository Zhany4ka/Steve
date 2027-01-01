package com.steve.ai.ai;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

/**
 * Builds request bodies for the supported chat providers.
 *
 * <p>Keeping this in the Forge-free core lets tests assert the exact JSON sent
 * to each API without starting an HTTP server or Minecraft.</p>
 */
public final class ChatRequestFactory {
    public static final double MIN_TEMPERATURE = 0.0;
    public static final double MAX_TEMPERATURE = 2.0;
    public static final int MIN_MAX_TOKENS = 1;
    public static final int MAX_MAX_TOKENS = 65_536;

    private ChatRequestFactory() {
    }

    /**
     * Request body for the OpenAI chat completions format, also used by Groq.
     */
    public static JsonObject openAiCompatible(String model, double temperature, int maxTokens,
                                              String systemPrompt, String userPrompt) {
        if (!ModelRules.isValid(model)) {
            throw new IllegalArgumentException("model name is invalid");
        }
        validateSampling(temperature, maxTokens);
        requireText(systemPrompt, "systemPrompt");
        requireText(userPrompt, "userPrompt");

        JsonObject body = new JsonObject();
        body.addProperty("model", model.strip());
        body.addProperty("temperature", temperature);
        body.addProperty("max_tokens", maxTokens);

        JsonArray messages = new JsonArray();
        messages.add(message("system", systemPrompt));
        messages.add(message("user", userPrompt));
        body.add("messages", messages);
        return body;
    }

    /**
     * Request body for Gemini generateContent. The system prompt uses Gemini's
     * dedicated {@code systemInstruction} field instead of being concatenated
     * into the user turn.
     */
    public static JsonObject gemini(double temperature, int maxTokens, String systemPrompt, String userPrompt) {
        validateSampling(temperature, maxTokens);
        requireText(systemPrompt, "systemPrompt");
        requireText(userPrompt, "userPrompt");

        JsonObject body = new JsonObject();

        JsonObject systemContent = new JsonObject();
        JsonArray systemParts = new JsonArray();
        JsonObject systemPart = new JsonObject();
        systemPart.addProperty("text", systemPrompt);
        systemParts.add(systemPart);
        systemContent.add("parts", systemParts);
        body.add("systemInstruction", systemContent);

        JsonObject userContent = new JsonObject();
        userContent.addProperty("role", "user");
        JsonArray userParts = new JsonArray();
        JsonObject userPart = new JsonObject();
        userPart.addProperty("text", userPrompt);
        userParts.add(userPart);
        userContent.add("parts", userParts);

        JsonArray contents = new JsonArray();
        contents.add(userContent);
        body.add("contents", contents);

        JsonObject generationConfig = new JsonObject();
        generationConfig.addProperty("temperature", temperature);
        generationConfig.addProperty("maxOutputTokens", maxTokens);
        body.add("generationConfig", generationConfig);
        return body;
    }

    private static JsonObject message(String role, String text) {
        JsonObject message = new JsonObject();
        message.addProperty("role", role);
        message.addProperty("content", text);
        return message;
    }

    private static void validateSampling(double temperature, int maxTokens) {
        if (!Double.isFinite(temperature) || temperature < MIN_TEMPERATURE || temperature > MAX_TEMPERATURE) {
            throw new IllegalArgumentException("temperature must be between 0.0 and 2.0");
        }
        if (maxTokens < MIN_MAX_TOKENS || maxTokens > MAX_MAX_TOKENS) {
            throw new IllegalArgumentException("maxTokens must be between 1 and " + MAX_MAX_TOKENS);
        }
    }

    private static void requireText(String value, String name) {
        if (value == null) {
            throw new IllegalArgumentException(name + " must not be null");
        }
    }
}
