package com.steve.ai.ai;

/**
 * Best-effort repairs for the two malformed JSON shapes models produce most
 * often: raw control characters inside strings and missing commas between
 * values. Repairs are string-aware and only run after strict parsing failed.
 */
public final class JsonRepair {
    private JsonRepair() {
    }

    public static String repair(String json) {
        if (json == null || json.isEmpty()) {
            return json;
        }
        String escaped = escapeControlCharsInStrings(json);
        String withoutTrailing = removeTrailingCommas(escaped);
        return insertMissingCommas(withoutTrailing);
    }

    static String escapeControlCharsInStrings(String json) {
        StringBuilder out = new StringBuilder(json.length() + 8);
        boolean inString = false;
        boolean escaped = false;
        for (int i = 0; i < json.length(); i++) {
            char c = json.charAt(i);
            if (!inString) {
                out.append(c);
                if (c == '"') {
                    inString = true;
                }
                continue;
            }
            if (escaped) {
                out.append(c);
                escaped = false;
            } else if (c == '\\') {
                out.append(c);
                escaped = true;
            } else if (c == '"') {
                out.append(c);
                inString = false;
            } else if (c == '\n') {
                out.append("\\n");
            } else if (c == '\r') {
                out.append("\\r");
            } else if (c == '\t') {
                out.append("\\t");
            } else if (c < 0x20) {
                out.append(String.format("\\u%04x", (int) c));
            } else {
                out.append(c);
            }
        }
        return out.toString();
    }

    static String removeTrailingCommas(String json) {
        StringBuilder out = new StringBuilder(json.length());
        boolean inString = false;
        boolean escaped = false;
        for (int i = 0; i < json.length(); i++) {
            char c = json.charAt(i);
            if (inString) {
                out.append(c);
                if (escaped) {
                    escaped = false;
                } else if (c == '\\') {
                    escaped = true;
                } else if (c == '"') {
                    inString = false;
                }
                continue;
            }
            if (c == '"') {
                inString = true;
                out.append(c);
                continue;
            }
            if (c == ',') {
                int next = i + 1;
                while (next < json.length() && Character.isWhitespace(json.charAt(next))) {
                    next++;
                }
                if (next < json.length() && (json.charAt(next) == '}' || json.charAt(next) == ']')) {
                    // Drop the comma but keep the whitespace that follows it.
                    continue;
                }
            }
            out.append(c);
        }
        return out.toString();
    }

    static String insertMissingCommas(String json) {
        StringBuilder out = new StringBuilder(json.length() + 8);
        boolean inString = false;
        boolean escaped = false;
        boolean hadWhitespace = false;
        char previousSignificant = 0;

        for (int i = 0; i < json.length(); i++) {
            char c = json.charAt(i);
            if (inString) {
                out.append(c);
                if (escaped) {
                    escaped = false;
                } else if (c == '\\') {
                    escaped = true;
                } else if (c == '"') {
                    inString = false;
                    previousSignificant = '"';
                    hadWhitespace = false;
                }
                continue;
            }
            if (Character.isWhitespace(c)) {
                out.append(c);
                hadWhitespace = true;
                continue;
            }
            if (c == '"') {
                if (needsComma(previousSignificant, c, hadWhitespace)) {
                    insertCommaBeforeTrailingWhitespace(out);
                }
                out.append(c);
                inString = true;
                continue;
            }
            if (needsComma(previousSignificant, c, hadWhitespace)) {
                insertCommaBeforeTrailingWhitespace(out);
            }
            out.append(c);
            previousSignificant = c;
            hadWhitespace = false;
        }
        return out.toString();
    }

    private static void insertCommaBeforeTrailingWhitespace(StringBuilder out) {
        int position = out.length();
        while (position > 0 && Character.isWhitespace(out.charAt(position - 1))) {
            position--;
        }
        out.insert(position, ',');
    }

    private static boolean needsComma(char previous, char current, boolean hadWhitespace) {
        if (!isValueEnd(previous)) {
            return false;
        }
        if (previous == '}' || previous == ']') {
            return current == '{' || current == '[' || current == '"';
        }
        // A number or literal followed by a quoted value or another container is
        // only ambiguous when whitespace separates them (`1 "b"`).
        if (current == '{' || current == '[') {
            return true;
        }
        return current == '"' && hadWhitespace;
    }

    private static boolean isValueEnd(char c) {
        return c == '}' || c == ']' || c == '"' || Character.isLetterOrDigit(c);
    }
}
