package com.steve.ai.util;

import java.util.Locale;

/**
 * Decides how a "follow" task's player parameter is interpreted.
 *
 * <p>An exact player-name match always wins. Only when no player has that name
 * is the value treated as a placeholder for "the nearest player"; this covers
 * the prompt's USE_NEARBY_PLAYER_NAME, plain me/you/self and model guesses like
 * PlayerName, in any letter case.</p>
 */
public final class PlayerTargetRules {
    private PlayerTargetRules() {
    }

    /**
     * Case-insensitive exact comparison of the requested and candidate names.
     */
    public static boolean matchesExact(String requestedName, String candidateName) {
        if (requestedName == null || candidateName == null) {
            return false;
        }
        return requestedName.strip().equalsIgnoreCase(candidateName.strip());
    }

    /**
     * Whether the requested name should be resolved to the nearest player after
     * no exact player-name match was found.
     */
    public static boolean isFallbackPlaceholder(String requestedName) {
        if (requestedName == null) {
            return true;
        }
        String normalized = requestedName.strip().toLowerCase(Locale.ROOT);
        if (normalized.isEmpty()) {
            return true;
        }
        return switch (normalized) {
            case "me", "you", "self", "myself", "yourself", "nearest", "nearest_player", "player" -> true;
            default -> normalized.contains("player")
                || normalized.contains("name")
                || normalized.contains("nearby")
                || normalized.startsWith("<")
                || normalized.startsWith("{");
        };
    }
}
