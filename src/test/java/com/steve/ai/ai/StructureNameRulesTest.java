package com.steve.ai.ai;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StructureNameRulesTest {

    @Test
    void acceptsTemplateStyleNames() {
        assertTrue(StructureNameRules.isValid("house"));
        assertTrue(StructureNameRules.isValid("old house"));
        assertTrue(StructureNameRules.isValid("power plant"));
        assertTrue(StructureNameRules.isValid("OldHouse"));
        assertTrue(StructureNameRules.isValid("castle-2"));
        assertTrue(StructureNameRules.isValid("tower_1"));
        assertTrue(StructureNameRules.isValid("дом"));
        assertTrue(StructureNameRules.isValid("a".repeat(StructureNameRules.MAX_NAME_LENGTH)));
    }

    @Test
    void rejectsTraversalSeparatorsDotsAndControlCharacters() {
        assertFalse(StructureNameRules.isValid(null));
        assertFalse(StructureNameRules.isValid(""));
        assertFalse(StructureNameRules.isValid("   "));
        assertFalse(StructureNameRules.isValid(".."));
        assertFalse(StructureNameRules.isValid("../secret"));
        assertFalse(StructureNameRules.isValid("..\\secret"));
        assertFalse(StructureNameRules.isValid("house/../../secret"));
        assertFalse(StructureNameRules.isValid("house.nbt"));
        assertFalse(StructureNameRules.isValid("C:house"));
        assertFalse(StructureNameRules.isValid("house\u0000"));
        assertFalse(StructureNameRules.isValid("house\n"));
    }

    @Test
    void rejectsLeadingTrailingWhitespaceAndOverlongNames() {
        assertFalse(StructureNameRules.isValid(" house"));
        assertFalse(StructureNameRules.isValid("house "));
        assertFalse(StructureNameRules.isValid("a".repeat(StructureNameRules.MAX_NAME_LENGTH + 1)));
    }

    @Test
    void normalizationLowercasesAndCollapsesWhitespace() {
        assertEquals("old house", StructureNameRules.normalize("  Old   House "));
        assertEquals("", StructureNameRules.normalize(null));
        assertEquals("power plant", StructureNameRules.normalize("Power\tPlant"));
    }

    @Test
    void compactFormIgnoresCaseSpacesAndUnderscores() {
        assertEquals("oldhouse", StructureNameRules.compact("Old House"));
        assertEquals("oldhouse", StructureNameRules.compact("old_house"));
        assertEquals("oldhouse", StructureNameRules.compact("OLDHOUSE"));
        assertEquals("powerplant", StructureNameRules.compact("power plant"));
        assertEquals("", StructureNameRules.compact(null));
    }

    @Test
    void displayNameStripsOnlyATrailingNbtSuffix() {
        assertEquals("old house", StructureNameRules.displayName("old house.nbt"));
        assertEquals("old house", StructureNameRules.displayName("old house.NBT"));
        assertEquals("house.nbt.backup", StructureNameRules.displayName("house.nbt.backup"));
        assertEquals("house", StructureNameRules.displayName("house"));
        assertEquals("", StructureNameRules.displayName(null));
    }

    @Test
    void templateFilesMatchFuzzily() {
        assertTrue(StructureNameRules.matchesTemplateFile("old house.nbt", "OldHouse"));
        assertTrue(StructureNameRules.matchesTemplateFile("old house.nbt", "old_house"));
        assertTrue(StructureNameRules.matchesTemplateFile("powerplant.nbt", "power plant"));
        assertTrue(StructureNameRules.matchesTemplateFile("house", "house"));
        assertFalse(StructureNameRules.matchesTemplateFile("house.nbt", "castle"));
        assertFalse(StructureNameRules.matchesTemplateFile("house.nbt", null));
        assertFalse(StructureNameRules.matchesTemplateFile(null, "house"));
        assertFalse(StructureNameRules.matchesTemplateFile("house.nbt", ""));
    }

    @Test
    void resourcePathUsesUnderscores() {
        assertEquals("old_house", StructureNameRules.resourcePath("Old House"));
        assertEquals("power_plant", StructureNameRules.resourcePath("power   plant"));
        assertEquals("castle", StructureNameRules.resourcePath("castle"));
    }

    @Test
    void reasonsNeverEchoTheRejectedValue() {
        String problem = StructureNameRules.problem("../private-secret").orElseThrow();
        assertFalse(problem.contains("private-secret"));
    }
}
