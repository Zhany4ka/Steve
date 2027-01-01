package com.steve.ai.ai;

import com.steve.ai.SteveMod;
import com.steve.ai.action.Task;

import java.util.List;

/**
 * Forge-facing adapter around {@link ResponseParserCore}.
 *
 * <p>All decoding lives in the core so it can be unit-tested without
 * Minecraft. This class only logs diagnostics and keeps the historical
 * {@link ParsedResponse} API used by the task planner and action executor.</p>
 */
public class ResponseParser {

    public static ParsedResponse parseAIResponse(String response) {
        ResponseParserCore.ParseResult result = ResponseParserCore.parse(response);
        if (!result.isSuccess()) {
            // Raw model output may echo prompts, so only the content-free reason is logged.
            SteveMod.LOGGER.error("Failed to parse AI response: {}", result.getError());
            return null;
        }
        if (!result.getWarnings().isEmpty()) {
            SteveMod.LOGGER.warn("AI response contained {} skipped entries (first: {})",
                result.getWarnings().size(), result.getWarnings().get(0));
        }
        ResponseParserCore.ParsedPlan plan = result.getPlan();
        return new ParsedResponse(plan.reasoning(), plan.plan(), plan.tasks());
    }

    public static class ParsedResponse {
        private final String reasoning;
        private final String plan;
        private final List<Task> tasks;

        public ParsedResponse(String reasoning, String plan, List<Task> tasks) {
            this.reasoning = reasoning;
            this.plan = plan;
            this.tasks = tasks == null ? List.of() : List.copyOf(tasks);
        }

        public String getReasoning() {
            return reasoning;
        }

        public String getPlan() {
            return plan;
        }

        public List<Task> getTasks() {
            return tasks;
        }
    }
}
