package com.steve.ai.ai;

import java.math.BigDecimal;

/**
 * Strict integer extraction for task parameter values.
 *
 * <p>Language models may send integers as JSON numbers or decimal strings.
 * Fractional values, non-finite doubles, booleans, containers and out-of-range
 * integers are rejected with {@code null} so callers can report a validation
 * problem instead of silently truncating.</p>
 */
public final class TaskNumbers {
    private TaskNumbers() {
    }

    /**
     * @return the value as an int, or null when it is not an exact integer in range
     */
    public static Integer asInt(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Number number) {
            double asDouble = number.doubleValue();
            if (!Double.isFinite(asDouble) || asDouble != Math.rint(asDouble)
                    || asDouble < Integer.MIN_VALUE || asDouble > Integer.MAX_VALUE) {
                return null;
            }
            return (int) asDouble;
        }
        if (value instanceof CharSequence text) {
            String trimmed = text.toString().strip();
            if (trimmed.isEmpty()) {
                return null;
            }
            try {
                return new BigDecimal(trimmed).intValueExact();
            } catch (NumberFormatException | ArithmeticException ignored) {
                return null;
            }
        }
        return null;
    }
}
