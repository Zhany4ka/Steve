package com.steve.ai.util;

import org.junit.jupiter.api.Test;

import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CombatTargetRulesTest {

    @Test
    void recognisesHostileCategoriesInAnyCaseAndWithPadding() {
        for (String category : new String[]{"hostile", "HOSTILE", " mob ", "monster", "any", "enemy", "enemies", "hostile mobs"}) {
            assertTrue(CombatTargetRules.isHostileCategory(category), category);
        }
    }

    @Test
    void ordinaryEntityNamesAreNotHostileCategories() {
        assertFalse(CombatTargetRules.isHostileCategory("creeper"));
        assertFalse(CombatTargetRules.isHostileCategory("zombie"));
        assertFalse(CombatTargetRules.isHostileCategory(null));
        assertFalse(CombatTargetRules.isHostileCategory(""));
    }

    @Test
    void hostileCategoriesMatchOnlyMonsters() {
        assertTrue(CombatTargetRules.matches("hostile", true, "minecraft:zombie"));
        assertFalse(CombatTargetRules.matches("hostile", false, "minecraft:cow"));
        assertTrue(CombatTargetRules.matches("any", true, "minecraft:creeper"));
        assertFalse(CombatTargetRules.matches("any", false, "minecraft:iron_golem"));
    }

    @Test
    void specificNamesMatchEntityIds() {
        assertTrue(CombatTargetRules.matches("creeper", true, "minecraft:creeper"));
        assertTrue(CombatTargetRules.matches("CREEPER", true, "minecraft:creeper"));
        assertTrue(CombatTargetRules.matches("zombie", true, "minecraft:zombie_villager"));
        assertTrue(CombatTargetRules.matches("cow", false, "minecraft:cow"));
        assertTrue(CombatTargetRules.matches("minecraft:creeper", true, "minecraft:creeper"));
        assertTrue(CombatTargetRules.matches("modid:custom_mob", true, "modid:custom_mob"));
    }

    @Test
    void specificNamesDoNotMatchUnrelatedEntities() {
        assertFalse(CombatTargetRules.matches("creeper", true, "minecraft:zombie"));
        assertFalse(CombatTargetRules.matches("skeleton", true, "minecraft:zombie"));
        assertFalse(CombatTargetRules.matches("zombie", true, "minecraft:iron_golem"));
    }

    @Test
    void nullAndBlankTargetsNeverMatch() {
        assertFalse(CombatTargetRules.matches(null, true, "minecraft:zombie"));
        assertFalse(CombatTargetRules.matches("", true, "minecraft:zombie"));
        assertFalse(CombatTargetRules.matches("   ", true, "minecraft:zombie"));
        assertFalse(CombatTargetRules.matches("creeper", true, null));
    }

    @Test
    void rulesAreIndependentOfDefaultLocale() {
        Locale previous = Locale.getDefault();
        try {
            Locale.setDefault(Locale.forLanguageTag("tr-TR"));
            assertTrue(CombatTargetRules.isHostileCategory("HOSTILE"));
            assertTrue(CombatTargetRules.matches("CREEPER", true, "minecraft:creeper"));
        } finally {
            Locale.setDefault(previous);
        }
    }
}
