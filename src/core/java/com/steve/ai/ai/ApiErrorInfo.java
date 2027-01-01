package com.steve.ai.ai;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

/**
 * Produces a short, log-safe description of a provider error response.
 *
 * <p>Logging whole response bodies leaks account metadata and can echo request
 * content or credentials. This helper extracts only the documented error
 * message/type fields, redacts credentials, collapses whitespace and bounds
 * the result length.</p>
 */
public final class ApiErrorInfo {
    public static final int MAX_MESSAGE_LENGTH = 200;

    private ApiErrorInfo() {
    }

    /**
     * @param responseBody provider response body, may be null
     * @param configuredSecret API key to redact, may be null
     * @return a bounded description that never contains the raw body verbatim
     */
    public static String summarize(String responseBody, String configuredSecret) {
        String extracted = extract(responseBody);
        String redacted = SecretRedactor.redact(extracted, configuredSecret);
        return truncate(collapseWhitespace(redacted), MAX_MESSAGE_LENGTH);
    }

    public static String summarize(String responseBody) {
        return summarize(responseBody, null);
    }

    private static String extract(String body) {
        if (body == null || body.isBlank()) {
            return "empty error body";
        }
        try {
            JsonElement root = JsonParser.parseString(body);
            if (!root.isJsonObject()) {
                return "unrecognized error response";
            }
            JsonObject object = root.getAsJsonObject();
            JsonElement error = object.get("error");
            if (error != null && error.isJsonObject()) {
                JsonObject errorObject = error.getAsJsonObject();
                String message = stringField(errorObject, "message");
                String type = firstNonBlank(
                    stringField(errorObject, "status"),
                    stringField(errorObject, "type"),
                    stringField(errorObject, "code"));
                if (message != null) {
                    return type == null ? message : type + ": " + message;
                }
                if (type != null) {
                    return type;
                }
                return "provider returned an error";
            }
            String message = stringField(object, "message");
            return message == null ? "unrecognized error response" : message;
        } catch (RuntimeException ignored) {
            return "unrecognized error response";
        }
    }

    private static String stringField(JsonObject object, String name) {
        JsonElement value = object.get(name);
        if (value == null || value.isJsonNull() || !value.isJsonPrimitive()) {
            return null;
        }
        String text = value.getAsString().strip();
        return text.isEmpty() ? null : text;
    }

    private static String firstNonBlank(String... values) {
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                return value;
            }
        }
        return null;
    }

    private static String collapseWhitespace(String text) {
        return text.replaceAll("\\s+", " ").strip();
    }

    private static String truncate(String text, int maxLength) {
        if (text.length() <= maxLength) {
            return text;
        }
        return text.substring(0, maxLength - 3) + "...";
    }
}
