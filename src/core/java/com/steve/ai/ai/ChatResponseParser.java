package com.steve.ai.ai;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

/**
 * Extracts the assistant text from an OpenAI-compatible chat completion.
 *
 * <p>OpenAI and Groq share this response shape. Parsing is defensive because a
 * single unexpected field used to throw a runtime exception inside the provider
 * client and lose the useful error classification.</p>
 */
public final class ChatResponseParser {
    private ChatResponseParser() {
    }

    public static Result parse(String responseBody) {
        if (responseBody == null || responseBody.isBlank()) {
            return Result.failure("empty response body");
        }
        JsonObject json;
        try {
            JsonElement root = JsonParser.parseString(responseBody);
            if (!root.isJsonObject()) {
                return Result.failure("response is not a JSON object");
            }
            json = root.getAsJsonObject();
        } catch (RuntimeException error) {
            return Result.failure("response is not valid JSON");
        }

        JsonElement error = json.get("error");
        if (error != null && !error.isJsonNull()) {
            return Result.failure("provider returned an error");
        }

        JsonElement choicesElement = json.get("choices");
        if (choicesElement == null || !choicesElement.isJsonArray() || choicesElement.getAsJsonArray().isEmpty()) {
            return Result.failure("response has no choices");
        }
        JsonElement firstChoice = choicesElement.getAsJsonArray().get(0);
        if (firstChoice == null || !firstChoice.isJsonObject()) {
            return Result.failure("first choice is not an object");
        }
        JsonObject choice = firstChoice.getAsJsonObject();

        String finishReason = "";
        JsonElement finishElement = choice.get("finish_reason");
        if (finishElement != null && finishElement.isJsonPrimitive()) {
            finishReason = finishElement.getAsString();
        }

        JsonElement messageElement = choice.get("message");
        if (messageElement == null || !messageElement.isJsonObject()) {
            return Result.failure("first choice has no message");
        }
        JsonElement contentElement = messageElement.getAsJsonObject().get("content");
        if (contentElement == null || contentElement.isJsonNull() || !contentElement.isJsonPrimitive()) {
            return Result.failure("message has no text content");
        }
        String content = contentElement.getAsString();
        if (content.isBlank()) {
            return Result.failure("message content is blank");
        }
        return Result.success(content, finishReason);
    }

    /** Immutable parse outcome: {@code content} is non-null on success, {@code error} otherwise. */
    public record Result(String content, String error, String finishReason, boolean truncated) {
        static Result success(String content, String finishReason) {
            return new Result(content, null, finishReason == null ? "" : finishReason,
                "length".equals(finishReason));
        }

        static Result failure(String error) {
            return new Result(null, error, "", false);
        }

        public boolean isSuccess() {
            return content != null;
        }
    }
}
