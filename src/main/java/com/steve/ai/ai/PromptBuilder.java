package com.steve.ai.ai;

import com.steve.ai.entity.SteveEntity;
import com.steve.ai.memory.WorldKnowledge;

/**
 * Forge-aware prompt adapter.
 *
 * <p>The prompt text itself lives in {@link PromptComposer}; this class only
 * snapshots the Steve's position and the scanned world knowledge.</p>
 */
public class PromptBuilder {

    public static String buildSystemPrompt() {
        return PromptComposer.buildSystemPrompt();
    }

    public static String buildUserPrompt(SteveEntity steve, String command, WorldKnowledge worldKnowledge) {
        PromptComposer.Situation situation = new PromptComposer.Situation(
            formatPosition(steve),
            worldKnowledge.getNearbyPlayerNames(),
            worldKnowledge.getNearbyEntitiesSummary(),
            worldKnowledge.getNearbyBlocksSummary(),
            worldKnowledge.getBiomeName());
        return PromptComposer.buildUserPrompt(situation, command);
    }

    private static String formatPosition(SteveEntity steve) {
        var pos = steve.blockPosition();
        return "[" + pos.getX() + ", " + pos.getY() + ", " + pos.getZ() + "]";
    }
}
