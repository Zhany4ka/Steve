package com.steve.ai.ai;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ModelRulesTest {

    @Test
    void acceptsCommonProviderModelNames() {
        assertTrue(ModelRules.isValid("gpt-4o-mini"));
        assertTrue(ModelRules.isValid("gpt-4-turbo-preview"));
        assertTrue(ModelRules.isValid("llama-3.1-8b-instant"));
        assertTrue(ModelRules.isValid("meta-llama/llama-4-scout-17b-16e-instruct"));
        assertTrue(ModelRules.isValid("gemini-2.5-flash"));
        assertTrue(ModelRules.isValid("models/gemini-1.5-pro"));
        assertTrue(ModelRules.isValid("  gpt-4o  "));
    }

    @Test
    void rejectsBlankOverlongAndInjectedNames() {
        assertFalse(ModelRules.isValid(null));
        assertFalse(ModelRules.isValid(""));
        assertFalse(ModelRules.isValid("   "));
        assertFalse(ModelRules.isValid("x".repeat(ModelRules.MAX_MODEL_LENGTH + 1)));
        assertFalse(ModelRules.isValid("gpt-4o; DROP TABLE"));
        assertFalse(ModelRules.isValid("gpt-4o\nnext-header"));
        assertFalse(ModelRules.isValid("gpt 4o"));
        assertFalse(ModelRules.isValid("../models/secret"));
    }

    @Test
    void orDefaultTrimsAndFallsBackForInvalidValues() {
        assertEquals("gpt-4o", ModelRules.orDefault("  gpt-4o ", "gpt-4-turbo-preview"));
        assertEquals("gpt-4-turbo-preview", ModelRules.orDefault(null, "gpt-4-turbo-preview"));
        assertEquals("gpt-4-turbo-preview", ModelRules.orDefault("   ", "gpt-4-turbo-preview"));
        assertEquals("gpt-4-turbo-preview", ModelRules.orDefault("gpt-4o; drop", "gpt-4-turbo-preview"));
    }
}
