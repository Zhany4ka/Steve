package com.steve.ai.util;

import java.util.Locale;

/**
 * Pure target-selection rules for the attack action.
 *
 * <p>A target string is either a hostile category ("hostile", "mob", "monster",
 * "any", "enemy") or a specific entity type name ("creeper", "zombie"). The
 * action still excludes players and other Steves before calling these rules.</p>
 */
public final class CombatTargetRules {
    private CombatTargetRules() {
    }

    public static boolean isHostileCategory(String targetType) {
        if (targetType == null) {
            return false;
        }
        String normalized = targetType.strip().toLowerCase(Locale.ROOT);
        return normalized.contains("mob")
            || normalized.contains("hostile")
            || normalized.contains("monster")
            || normalized.equals("any")
            || normalized.equals("enemy")
            || normalized.equals("enemies");
    }

    /**
     * @param targetType requested target, may be null or blank
     * @param candidateIsMonster whether the candidate is an instance of Monster
     * @param entityTypeName the candidate's registry id, e.g. "minecraft:creeper"
     */
    public static boolean matches(String targetType, boolean candidateIsMonster, String entityTypeName) {
        if (targetType == null || targetType.isBlank()) {
            return false;
        }
        if (isHostileCategory(targetType)) {
            return candidateIsMonster;
        }
        if (entityTypeName == null) {
            return false;
        }
        String requested = targetType.strip().toLowerCase(Locale.ROOT);
        String candidate = entityTypeName.toLowerCase(Locale.ROOT);
        return candidate.equals(requested)
            || candidate.endsWith(":" + requested)
            || candidate.contains(requested);
    }
}
