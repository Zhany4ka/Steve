package com.steve.ai.ai;

/**
 * Normalizes a player command before it is embedded in a prompt.
 *
 * <p>Commands arrive from chat input and may contain line breaks, control
 * characters or quotes that would break the prompt's quoting and structure.
 * Sanitization collapses whitespace, strips control characters, escapes quotes
 * and backslashes, and bounds the length.</p>
 */
public final class PromptCommand {
    public static final int MAX_PROMPT_LENGTH = 512;

    private PromptCommand() {
    }

    /**
     * Returns a single-line, escaped, length-bounded form of the command, or an
     * empty string when the command is null or contains only whitespace/control
     * characters.
     */
    public static String sanitize(String command) {
        if (command == null || command.isEmpty()) {
            return "";
        }
        StringBuilder out = new StringBuilder(Math.min(command.length(), MAX_PROMPT_LENGTH));
        boolean pendingSpace = false;
        int index = 0;
        while (index < command.length()) {
            int codePoint = command.codePointAt(index);
            index += Character.charCount(codePoint);
            boolean whitespaceLike = Character.isWhitespace(codePoint)
                || Character.isSpaceChar(codePoint)
                || Character.isISOControl(codePoint);
            if (whitespaceLike) {
                if (out.length() > 0) {
                    pendingSpace = true;
                }
                continue;
            }
            int needed = 1 + (codePoint == '"' || codePoint == '\\' ? 1 : 0);
            if (out.length() + (pendingSpace ? 1 : 0) + needed > MAX_PROMPT_LENGTH) {
                break;
            }
            if (pendingSpace) {
                out.append(' ');
                pendingSpace = false;
            }
            if (codePoint == '"' || codePoint == '\\') {
                out.append('\\');
            }
            out.appendCodePoint(codePoint);
        }
        return out.toString();
    }

    public static boolean isBlankCommand(String command) {
        return sanitize(command).isEmpty();
    }
}
