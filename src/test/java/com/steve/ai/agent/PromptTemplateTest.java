package com.steve.ai.agent;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PromptTemplateTest {

    @Test
    void fromTemplateFindsIdentifierPlaceholdersOnly() {
        PromptTemplate template = PromptTemplate.fromTemplate(
            "{\"reasoning\":\"brief\",\"plan\":\"x\"} {steve_name}: {input}");
        assertEquals(List.of("steve_name", "input"), template.getInputVariables());
    }

    @Test
    void fromTemplateDeduplicatesInFirstAppearanceOrder() {
        PromptTemplate template = PromptTemplate.fromTemplate("{input} {name} {input} {name}");
        assertEquals(List.of("input", "name"), template.getInputVariables());
    }

    @Test
    void fromTemplateHandlesTemplateWithoutPlaceholders() {
        PromptTemplate template = PromptTemplate.fromTemplate("plain text with {not an identifier} braces");
        assertEquals(List.of(), template.getInputVariables());
        assertEquals("plain text with {not an identifier} braces", template.format(Map.of()));
    }

    @Test
    void rejectsNullAndMalformedInput() {
        assertThrows(IllegalArgumentException.class, () -> PromptTemplate.fromTemplate(null));
        assertThrows(IllegalArgumentException.class, () -> new PromptTemplate(null));
        assertThrows(IllegalArgumentException.class, () -> new PromptTemplate("x", (String[]) null));
        assertThrows(IllegalArgumentException.class, () -> new PromptTemplate("x", (String) null));
        assertThrows(IllegalArgumentException.class, () -> new PromptTemplate("x", "bad-name"));
        assertThrows(IllegalArgumentException.class, () -> new PromptTemplate("x", "with space"));
        assertThrows(IllegalArgumentException.class, () -> new PromptTemplate("x", "1startsWithDigit"));
    }

    @Test
    void gettersReturnImmutableData() {
        PromptTemplate template = new PromptTemplate("{a} {b}", "a", "a", "b");
        assertEquals("{a} {b}", template.getTemplate());
        assertEquals(List.of("a", "b"), template.getInputVariables());
        assertThrows(UnsupportedOperationException.class, () -> template.getInputVariables().add("c"));
    }

    @Test
    void formatReplacesDeclaredVariables() {
        PromptTemplate template = new PromptTemplate("{a} and {b}", "a", "b");
        assertEquals("1 and 2", template.format(Map.of("a", 1, "b", 2)));
    }

    @Test
    void formatLeavesMissingAndNullValuesUntouched() {
        PromptTemplate template = new PromptTemplate("{a} and {b}", "a", "b");
        Map<String, Object> withNull = new HashMap<>();
        withNull.put("a", "x");
        withNull.put("b", null);
        assertEquals("x and {b}", template.format(withNull));
        assertEquals("{a} and {b}", template.format(null));
        assertEquals("x and {b}", template.format(Map.of("a", "x", "extra", "ignored")));
    }

    @Test
    void formatIgnoresUndeclaredPlaceholders() {
        PromptTemplate template = new PromptTemplate("{a} {unknown}", "a");
        assertEquals("x {unknown}", template.format(Map.of("a", "x", "unknown", "ignored")));
    }

    @Test
    void formatWorksWithJsonLikeExamples() {
        PromptTemplate template = PromptTemplate.fromTemplate("Example {\"reasoning\":\"x\"} for {name}");
        assertEquals("Example {\"reasoning\":\"x\"} for Alex",
            template.format(Map.of("name", "Alex")));
    }

    @Test
    void formatHandlesReplacementSpecialCharactersLiterally() {
        PromptTemplate template = new PromptTemplate("{a}", "a");
        String tricky = "$1 \\ {b} %s";
        assertEquals(tricky + " {b}", new PromptTemplate("{a} {b}", "a", "b").format(new HashMap<>(Map.of("a", tricky))));
    }

    @Test
    void valuesAreNotSubstitutedAgainWhenTheyContainPlaceholders() {
        PromptTemplate template = new PromptTemplate("{a} then {b}", "a", "b");
        assertEquals("use {b} here then B",
            template.format(Map.of("a", "use {b} here", "b", "B")));
    }

    @Test
    void regexSpecialCharactersInValuesAreLiteral() {
        PromptTemplate template = new PromptTemplate("path={path}", "path");
        assertEquals("path=$1\\servers\\name",
            template.format(Map.of("path", "$1\\servers\\name")));
    }

    @Test
    void validateReportsMissingVariablesInDeclarationOrder() {
        PromptTemplate template = new PromptTemplate("{a} {b} {c}", "a", "b", "c");
        Map<String, Object> values = new HashMap<>();
        values.put("c", "3");
        values.put("a", null);
        assertEquals(List.of("a", "b"), template.validate(values));
        assertTrue(template.validate(Map.of("a", 1, "b", 2, "c", 3, "extra", 4)).isEmpty());
        assertEquals(List.of("a", "b", "c"), template.validate(null));
        assertTrue(new PromptTemplate("plain").validate(null).isEmpty());
    }

    @Test
    void formatStrictRequiresEveryDeclaredVariable() {
        PromptTemplate template = new PromptTemplate("{a} and {b}", "a", "b");
        assertEquals("1 and 2", template.formatStrict(Map.of("a", 1, "b", 2)));
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
            () -> template.formatStrict(Map.of("a", 1)));
        assertTrue(error.getMessage().contains("b"));
        assertThrows(IllegalArgumentException.class, () -> template.formatStrict(null));
    }

    @Test
    void strictModeIgnoresUndeclaredPlaceholders() {
        PromptTemplate template = new PromptTemplate("{a} {not_declared}", "a");
        assertEquals("x {not_declared}", template.formatStrict(Map.of("a", "x")));
    }

    @Test
    void strictErrorsDoNotEchoSuppliedValues() {
        PromptTemplate template = new PromptTemplate("{a} {b}", "a", "b");
        String secret = "private-value-12345";
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
            () -> template.formatStrict(Map.of("a", secret)));
        assertTrue(!error.getMessage().contains(secret));
    }
}
