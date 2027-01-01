package com.steve.ai.action;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * One executable step produced by the planning model.
 *
 * <p>Instances are immutable: the parameter map is copied on construction so
 * callers cannot mutate a queued task behind the executor's back.</p>
 */
public class Task {
    private final String action;
    private final Map<String, Object> parameters;

    public Task(String action, Map<String, Object> parameters) {
        if (action == null || action.isBlank()) {
            throw new IllegalArgumentException("action must not be null or blank");
        }
        if (parameters == null) {
            throw new IllegalArgumentException("parameters must not be null");
        }
        this.action = action;
        this.parameters = Collections.unmodifiableMap(new LinkedHashMap<>(parameters));
    }

    public String getAction() {
        return action;
    }

    public Map<String, Object> getParameters() {
        return parameters;
    }

    public Object getParameter(String key) {
        return parameters.get(key);
    }

    public String getStringParameter(String key) {
        Object value = parameters.get(key);
        return value != null ? value.toString() : null;
    }

    public String getStringParameter(String key, String defaultValue) {
        Object value = parameters.get(key);
        return value != null ? value.toString() : defaultValue;
    }

    public int getIntParameter(String key, int defaultValue) {
        Object value = parameters.get(key);
        if (value instanceof Number number) {
            return number.intValue();
        }
        if (value instanceof CharSequence text) {
            // Models sometimes quote numeric parameters ("quantity": "8").
            try {
                return new java.math.BigDecimal(text.toString().trim()).intValueExact();
            } catch (NumberFormatException | ArithmeticException ignored) {
                return defaultValue;
            }
        }
        return defaultValue;
    }

    public long getLongParameter(String key, long defaultValue) {
        Object value = parameters.get(key);
        if (value instanceof Number number) {
            return number.longValue();
        }
        if (value instanceof CharSequence text) {
            try {
                return new java.math.BigDecimal(text.toString().trim()).longValueExact();
            } catch (NumberFormatException | ArithmeticException ignored) {
                return defaultValue;
            }
        }
        return defaultValue;
    }

    public double getDoubleParameter(String key, double defaultValue) {
        Object value = parameters.get(key);
        double parsed;
        if (value instanceof Number number) {
            parsed = number.doubleValue();
        } else if (value instanceof CharSequence text) {
            try {
                parsed = Double.parseDouble(text.toString().trim());
            } catch (NumberFormatException ignored) {
                return defaultValue;
            }
        } else {
            return defaultValue;
        }
        // JSON cannot carry NaN or infinity, so a non-finite value signals bad model output.
        return Double.isFinite(parsed) ? parsed : defaultValue;
    }

    public boolean getBooleanParameter(String key, boolean defaultValue) {
        Object value = parameters.get(key);
        if (value instanceof Boolean flag) {
            return flag;
        }
        if (value instanceof CharSequence text) {
            String normalized = text.toString().trim();
            if (normalized.equalsIgnoreCase("true")) {
                return true;
            }
            if (normalized.equalsIgnoreCase("false")) {
                return false;
            }
        }
        return defaultValue;
    }

    public java.util.List<String> getStringListParameter(String key, java.util.List<String> defaultValue) {
        Object value = parameters.get(key);
        if (!(value instanceof Iterable<?> items)) {
            return defaultValue;
        }
        java.util.List<String> result = new java.util.ArrayList<>();
        for (Object item : items) {
            if (item != null) {
                result.add(item.toString());
            }
        }
        return result;
    }

    public boolean hasParameters(String... keys) {
        for (String key : keys) {
            // A key mapped to null is as unusable as a missing key.
            if (parameters.get(key) == null) {
                return false;
            }
        }
        return true;
    }

    @Override
    public String toString() {
        return "Task{action='" + action + "', parameters=" + parameters + "}";
    }
}
