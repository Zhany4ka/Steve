package com.steve.ai.agent;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Immutable prompt template with named {@code {variable}} placeholders.
 *
 * <p>Only identifier-shaped placeholders are treated as variables, so JSON
 * examples such as {@code {"reasoning": "..."}} inside a prompt are not
 * mistaken for template fields.</p>
 */
public class PromptTemplate {
    private static final Pattern VARIABLE = Pattern.compile("\\{([A-Za-z_][A-Za-z0-9_]*)}");
    private static final Pattern IDENTIFIER = Pattern.compile("[A-Za-z_][A-Za-z0-9_]*");

    private final String template;
    private final List<String> inputVariables;
    private final Set<String> declaredVariables;

    public PromptTemplate(String template, String... inputVariables) {
        if (template == null) {
            throw new IllegalArgumentException("template must not be null");
        }
        if (inputVariables == null) {
            throw new IllegalArgumentException("inputVariables must not be null");
        }
        Set<String> variables = new LinkedHashSet<>();
        for (String variable : inputVariables) {
            if (variable == null || !IDENTIFIER.matcher(variable).matches()) {
                throw new IllegalArgumentException("variable names must be identifiers");
            }
            variables.add(variable);
        }
        this.template = template;
        this.inputVariables = List.copyOf(variables);
        this.declaredVariables = Set.copyOf(variables);
    }

    public String getTemplate() {
        return template;
    }

    public List<String> getInputVariables() {
        return inputVariables;
    }

    /**
     * Lenient formatting: declared variables with non-null values are replaced,
     * missing or null values leave their placeholder untouched.
     */
    public String format(Map<String, Object> values) {
        return render(values, false);
    }

    /**
     * Strict formatting: every declared variable must have a non-null value.
     *
     * @throws IllegalArgumentException when a declared variable is missing
     */
    public String formatStrict(Map<String, Object> values) {
        return render(values, true);
    }

    /**
     * Returns declared variables that are absent or mapped to null, in declaration order.
     */
    public List<String> validate(Map<String, Object> values) {
        Map<String, Object> safeValues = values == null ? Map.of() : values;
        List<String> missing = new ArrayList<>();
        for (String variable : inputVariables) {
            if (safeValues.get(variable) == null) {
                missing.add(variable);
            }
        }
        return List.copyOf(missing);
    }

    /**
     * Single-pass rendering. Each placeholder is resolved against the original
     * template, so a value that happens to contain another placeholder ({@code {b}})
     * is inserted literally instead of being substituted again.
     */
    private String render(Map<String, Object> values, boolean strict) {
        Map<String, Object> safeValues = values == null ? Map.of() : values;
        Matcher matcher = VARIABLE.matcher(template);
        StringBuilder output = new StringBuilder(template.length());
        while (matcher.find()) {
            String name = matcher.group(1);
            String replacement;
            if (!declaredVariables.contains(name)) {
                replacement = matcher.group();
            } else {
                Object value = safeValues.get(name);
                if (value == null) {
                    if (strict) {
                        throw new IllegalArgumentException("Missing template variable: " + name);
                    }
                    replacement = matcher.group();
                } else {
                    replacement = value.toString();
                }
            }
            matcher.appendReplacement(output, Matcher.quoteReplacement(replacement));
        }
        matcher.appendTail(output);
        return output.toString();
    }

    /**
     * Builds a template from its placeholders. Variables are collected in first
     * appearance order and de-duplicated.
     */
    public static PromptTemplate fromTemplate(String template) {
        if (template == null) {
            throw new IllegalArgumentException("template must not be null");
        }
        Matcher matcher = VARIABLE.matcher(template);
        List<String> variables = new ArrayList<>();
        while (matcher.find()) {
            String name = matcher.group(1);
            if (!variables.contains(name)) {
                variables.add(name);
            }
        }
        return new PromptTemplate(template, variables.toArray(String[]::new));
    }
}
