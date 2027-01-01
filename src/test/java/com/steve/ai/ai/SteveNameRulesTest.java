package com.steve.ai.ai;

import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SteveNameRulesTest {

    @Test
    void acceptsSimpleAndSpacedNames() {
        assertTrue(SteveNameRules.isValid("Bob"));
        assertTrue(SteveNameRules.isValid("Alex_2"));
        assertTrue(SteveNameRules.isValid("a-b"));
        assertTrue(SteveNameRules.isValid("Bob Smith"));
        assertTrue(SteveNameRules.isValid("Женя"));
        assertTrue(SteveNameRules.isValid("a".repeat(SteveNameRules.MAX_LENGTH)));
    }

    @Test
    void rejectsEmptyNullAndOverlongNames() {
        assertFalse(SteveNameRules.isValid(null));
        assertFalse(SteveNameRules.isValid(""));
        assertFalse(SteveNameRules.isValid("   "));
        assertFalse(SteveNameRules.isValid("a".repeat(SteveNameRules.MAX_LENGTH + 1)));
    }

    @Test
    void rejectsNamesThatBreakCommandsOrFormatting() {
        assertFalse(SteveNameRules.isValid("Bob\"Carl"));
        assertFalse(SteveNameRules.isValid("Bob\\Carl"));
        assertFalse(SteveNameRules.isValid("Bob,Carl"));
        assertFalse(SteveNameRules.isValid("Bob\nCarl"));
        assertFalse(SteveNameRules.isValid("Bob\tCarl"));
        assertFalse(SteveNameRules.isValid("§cBob"));
        assertFalse(SteveNameRules.isValid("Bob; rm -rf"));
        assertFalse(SteveNameRules.isValid("Bob?"));
    }

    @Test
    void rejectsLeadingAndTrailingWhitespace() {
        assertFalse(SteveNameRules.isValid(" Bob"));
        assertFalse(SteveNameRules.isValid("Bob "));
        assertEquals("Bob", SteveNameRules.normalize("  Bob  "));
        assertEquals("", SteveNameRules.normalize(null));
    }

    @Test
    void reasonsNeverEchoTheRejectedValue() {
        Optional<String> problem = SteveNameRules.problem("secret\u0000value");
        assertTrue(problem.isPresent());
        assertFalse(problem.get().contains("secret"));
    }

    @Test
    void quoteLeavesSimpleNamesUnquoted() {
        assertEquals("Bob", SteveNameRules.quote("Bob"));
        assertEquals("Alex_2", SteveNameRules.quote("Alex_2"));
        assertEquals("a-b", SteveNameRules.quote("a-b"));
    }

    @Test
    void quoteWrapsNamesWithSpacesAndEscapesLegacyQuotes() {
        assertEquals("\"Bob Smith\"", SteveNameRules.quote("Bob Smith"));
        assertEquals("\"old\\\"name\"", SteveNameRules.quote("old\"name"));
        assertEquals("\"old\\\\name\"", SteveNameRules.quote("old\\name"));
        assertEquals("\"\"", SteveNameRules.quote(""));
        assertEquals("\"\"", SteveNameRules.quote(null));
    }
}
