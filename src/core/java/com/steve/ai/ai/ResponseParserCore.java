package com.steve.ai.ai;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.steve.ai.action.Task;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Forge-free parser for the JSON plan format requested by the system prompt.
 *
 * <p>Parsing never throws and never puts raw model output into error text:
 * model responses can echo user prompts, so callers only receive a short,
 * content-free reason for failures and indexed warnings for skipped tasks.</p>
 */
public final class ResponseParserCore {
    /** Plans are tiny; anything larger is truncated output or prompt echo. */
    public static final int MAX_RESPONSE_CHARS = 65_536;
    /** Bounds the queue a single model response can create. */
    public static final int MAX_TASKS = 64;

    private ResponseParserCore() {
    }

    public static ParseResult parse(String response) {
        if (response == null) {
            return ParseResult.failure("response is null");
        }
        if (response.isBlank()) {
            return ParseResult.failure("response is empty");
        }
        if (response.length() > MAX_RESPONSE_CHARS) {
            return ParseResult.failure("response too large (" + response.length() + " chars)");
        }

        List<String> candidates = JsonObjectExtractor.candidates(response);
        if (candidates.isEmpty()) {
            return ParseResult.failure("no JSON object found in response");
        }

        JsonObject json = parseFirstObject(candidates);
        if (json == null) {
            return ParseResult.failure("no valid JSON object in response");
        }

        List<String> warnings = new ArrayList<>();
        String reasoning = optionalString(json.get("reasoning"));
        String plan = optionalString(json.get("plan"));
        List<Task> tasks = parseTasks(json, warnings);

        return ParseResult.success(new ParsedPlan(reasoning, plan, tasks), warnings);
    }

    private static JsonObject parseFirstObject(List<String> candidates) {
        for (String candidate : candidates) {
            JsonObject direct = tryParseObject(candidate);
            if (direct != null) {
                return direct;
            }
            String repaired = JsonRepair.repair(candidate);
            if (!repaired.equals(candidate)) {
                JsonObject repairedObject = tryParseObject(repaired);
                if (repairedObject != null) {
                    return repairedObject;
                }
            }
        }
        return null;
    }

    private static JsonObject tryParseObject(String text) {
        try {
            JsonElement element = JsonParser.parseString(text);
            return element.isJsonObject() ? element.getAsJsonObject() : null;
        } catch (RuntimeException error) {
            return null;
        }
    }

    private static String optionalString(JsonElement value) {
        return value != null && value.isJsonPrimitive() ? value.getAsString() : "";
    }

    private static List<Task> parseTasks(JsonObject json, List<String> warnings) {
        List<Task> tasks = new ArrayList<>();
        JsonElement tasksElement = json.get("tasks");
        if (tasksElement == null || !tasksElement.isJsonArray()) {
            warnings.add("tasks is missing or not an array");
            return tasks;
        }
        JsonArray array = tasksElement.getAsJsonArray();
        for (int index = 0; index < array.size(); index++) {
            if (tasks.size() >= MAX_TASKS) {
                warnings.add("tasks after index " + (MAX_TASKS - 1) + " were ignored");
                break;
            }
            JsonElement element = array.get(index);
            if (!element.isJsonObject()) {
                warnings.add("tasks[" + index + "] is not an object and was skipped");
                continue;
            }
            Task task = parseTask(element.getAsJsonObject(), warnings, index);
            if (task != null) {
                tasks.add(task);
            }
        }
        return tasks;
    }

    private static Task parseTask(JsonObject taskObj, List<String> warnings, int index) {
        JsonElement actionValue = taskObj.get("action");
        if (actionValue == null || !actionValue.isJsonPrimitive() || !actionValue.getAsJsonPrimitive().isString()) {
            warnings.add("tasks[" + index + "]: action is missing or not a string");
            return null;
        }
        String action = actionValue.getAsString().strip().toLowerCase(Locale.ROOT);
        if (action.isEmpty()) {
            warnings.add("tasks[" + index + "]: action is blank");
            return null;
        }

        Map<String, Object> parameters = new LinkedHashMap<>();
        JsonElement parametersElement = taskObj.get("parameters");
        if (parametersElement != null && !parametersElement.isJsonNull()) {
            JsonObject parametersObject = parametersElement.isJsonObject()
                ? parametersElement.getAsJsonObject()
                : parseParametersString(parametersElement, warnings, index);
            if (parametersObject == null) {
                warnings.add("tasks[" + index + "]: parameters is not an object and was ignored");
            } else {
                convertParameters(parametersObject, parameters, warnings, index);
            }
        }
        return new Task(action, parameters);
    }

    private static JsonObject parseParametersString(JsonElement parametersElement, List<String> warnings, int index) {
        if (!parametersElement.isJsonPrimitive() || !parametersElement.getAsJsonPrimitive().isString()) {
            return null;
        }
        try {
            JsonElement nested = JsonParser.parseString(parametersElement.getAsString());
            return nested.isJsonObject() ? nested.getAsJsonObject() : null;
        } catch (RuntimeException error) {
            warnings.add("tasks[" + index + "]: parameters string is not valid JSON");
            return null;
        }
    }

    private static void convertParameters(JsonObject parametersObject, Map<String, Object> target,
                                          List<String> warnings, int index) {
        for (String key : parametersObject.keySet()) {
            JsonElement value = parametersObject.get(key);
            if (value == null || value.isJsonNull()) {
                continue;
            }
            if (value.isJsonPrimitive()) {
                target.put(key, convertPrimitive(value));
            } else if (value.isJsonArray()) {
                List<Object> list = new ArrayList<>();
                for (JsonElement element : value.getAsJsonArray()) {
                    if (element != null && element.isJsonPrimitive()) {
                        list.add(convertPrimitive(element));
                    } else if (element != null && !element.isJsonNull()) {
                        warnings.add("tasks[" + index + "].parameters." + key + ": unsupported array element ignored");
                    }
                }
                target.put(key, list);
            } else {
                warnings.add("tasks[" + index + "].parameters." + key + ": nested object ignored");
            }
        }
    }

    private static Object convertPrimitive(JsonElement value) {
        if (value.getAsJsonPrimitive().isNumber()) {
            return canonicalNumber(value);
        }
        if (value.getAsJsonPrimitive().isBoolean()) {
            return value.getAsBoolean();
        }
        return value.getAsString();
    }

    /**
     * Gson exposes numbers as a lazy CharSequence-backed type with identity
     * equality. Convert them to ordinary Integer/Long/Double values so tasks
     * compare and behave like any other Java number.
     */
    private static Number canonicalNumber(JsonElement value) {
        String lexeme = value.getAsJsonPrimitive().getAsString();
        try {
            boolean integral = lexeme.indexOf('.') < 0 && lexeme.indexOf('e') < 0 && lexeme.indexOf('E') < 0;
            if (integral) {
                long asLong = Long.parseLong(lexeme);
                if (asLong >= Integer.MIN_VALUE && asLong <= Integer.MAX_VALUE) {
                    return Integer.valueOf((int) asLong);
                }
                return Long.valueOf(asLong);
            }
            double asDouble = Double.parseDouble(lexeme);
            if (Double.isFinite(asDouble)) {
                return Double.valueOf(asDouble);
            }
        } catch (NumberFormatException ignored) {
            // Fall through to the original representation.
        }
        return value.getAsNumber();
    }

    /** Result of a parse attempt; exactly one of {@code plan} and {@code error} is set. */
    public static final class ParseResult {
        private final ParsedPlan plan;
        private final String error;
        private final List<String> warnings;

        private ParseResult(ParsedPlan plan, String error, List<String> warnings) {
            this.plan = plan;
            this.error = error;
            this.warnings = List.copyOf(warnings);
        }

        static ParseResult success(ParsedPlan plan, List<String> warnings) {
            return new ParseResult(plan, null, warnings);
        }

        static ParseResult failure(String error) {
            return new ParseResult(null, error, List.of());
        }

        public boolean isSuccess() {
            return plan != null;
        }

        public ParsedPlan getPlan() {
            return plan;
        }

        public String getError() {
            return error;
        }

        public List<String> getWarnings() {
            return warnings;
        }
    }

    /** Decoded plan payload. The task list is immutable. */
    public record ParsedPlan(String reasoning, String plan, List<Task> tasks) {
        public ParsedPlan {
            tasks = List.copyOf(tasks);
        }
    }
}
