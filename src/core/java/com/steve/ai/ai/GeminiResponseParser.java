package com.steve.ai.ai;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

/**
 * Extracts generated text from a Gemini generateContent response.
 *
 * <p>Gemini may return several parts, omit text parts for thought or tool
 * candidates, and report blocking through {@code promptFeedback}. The previous
 * inline parser only looked at the first part and threw on unexpected shapes.
 * This version joins all text parts and reports finish reasons explicitly.</p>
 */
public final class GeminiResponseParser {
    private GeminiResponseParser() {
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

        JsonElement promptFeedback = json.get("promptFeedback");
        if (promptFeedback != null && promptFeedback.isJsonObject()) {
            JsonElement blockReason = promptFeedback.getAsJsonObject().get("blockReason");
            if (blockReason != null && blockReason.isJsonPrimitive() && !blockReason.getAsString().isBlank()) {
                return Result.failure("prompt was blocked by the provider");
            }
        }

        JsonElement candidatesElement = json.get("candidates");
        if (candidatesElement == null || !candidatesElement.isJsonArray()
                || candidatesElement.getAsJsonArray().isEmpty()) {
            return Result.failure("response has no candidates");
        }
        JsonElement firstCandidate = candidatesElement.getAsJsonArray().get(0);
        if (firstCandidate == null || !firstCandidate.isJsonObject()) {
            return Result.failure("first candidate is not an object");
        }
        JsonObject candidate = firstCandidate.getAsJsonObject();

        String finishReason = "";
        JsonElement finishElement = candidate.get("finishReason");
        if (finishElement != null && finishElement.isJsonPrimitive()) {
            finishReason = finishElement.getAsString();
        }

        JsonElement contentElement = candidate.get("content");
        if (contentElement == null || !contentElement.isJsonObject()) {
            return Result.failure("candidate has no content");
        }
        JsonElement partsElement = contentElement.getAsJsonObject().get("parts");
        if (partsElement == null || !partsElement.isJsonArray()) {
            return Result.failure("candidate has no content parts");
        }
        JsonArray parts = partsElement.getAsJsonArray();
        StringBuilder text = new StringBuilder();
        for (JsonElement part : parts) {
            if (part == null || !part.isJsonObject()) {
                continue;
            }
            JsonElement partText = part.getAsJsonObject().get("text");
            if (partText != null && partText.isJsonPrimitive()) {
                text.append(partText.getAsString());
            }
        }
        if (text.length() == 0 || text.toString().isBlank()) {
            return Result.failure("candidate has no text content");
        }
        return Result.success(text.toString(), finishReason);
    }

    /** Immutable parse outcome: {@code content} is non-null on success, {@code error} otherwise. */
    public record Result(String content, String error, String finishReason, boolean truncated) {
        static Result success(String content, String finishReason) {
            return new Result(content, null, finishReason == null ? "" : finishReason,
                "MAX_TOKENS".equals(finishReason));
        }

        static Result failure(String error) {
            return new Result(null, error, "", false);
        }

        public boolean isSuccess() {
            return content != null;
        }
    }
}
