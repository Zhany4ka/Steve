package com.steve.ai.ai;

/**
 * Forge-free builder for the system and user prompts sent to the planning
 * model. Keeping the text in the core lets tests check that examples stay
 * valid JSON and match the task schema.
 */
public final class PromptComposer {
    public static final int MAX_FIELD_LENGTH = 256;
    public static final String UNKNOWN = "unknown";
    public static final String UNKNOWN_POSITION = "[?, ?, ?]";

    private PromptComposer() {
    }

    /**
     * Snapshot of the world facts included in the user prompt. Null or blank
     * fields are replaced with safe defaults and every field is reduced to one
     * bounded line.
     */
    public record Situation(String position, String nearbyPlayers, String nearbyEntities,
                            String nearbyBlocks, String biome) {
        public Situation {
            position = field(position, UNKNOWN_POSITION);
            nearbyPlayers = field(nearbyPlayers, UNKNOWN);
            nearbyEntities = field(nearbyEntities, UNKNOWN);
            nearbyBlocks = field(nearbyBlocks, UNKNOWN);
            biome = field(biome, UNKNOWN);
        }
    }

    public static String buildSystemPrompt() {
        return """
            You are a Minecraft AI agent. Respond ONLY with valid JSON, no extra text.

            FORMAT (strict JSON):
            {"reasoning": "brief thought", "plan": "action description", "tasks": [{"action": "type", "parameters": {...}}]}

            ACTIONS:
            - attack: {"target": "hostile"} (a mob category or a specific mob name)
            - build: {"structure": "house", "blocks": ["oak_planks", "cobblestone", "glass_pane"], "dimensions": [9, 6, 9]}
            - mine: {"block": "iron", "quantity": 8} (resources: iron, diamond, coal, gold, copper, redstone, lapis, emerald)
            - follow: {"player": "NAME"}
            - pathfind: {"x": 0, "y": 64, "z": 0}
            - place: {"block": "cobblestone", "x": 0, "y": 64, "z": 0}

            RULES:
            1. ALWAYS use "hostile" for attack target unless the player names a specific mob.
            2. STRUCTURE OPTIONS: house, castle, tower, barn, modern, wall, platform, box (procedural);
               oldhouse and powerplant are NBT templates (auto-size), as is any NBT file in structures/.
            3. Dimensions are [width, height, depth] for procedural builds. Defaults: house and modern 9x6x9, castle 14x10x14, tower 6x6x16, barn 12x8x14, wall 12x6x1, platform 9x1x9, box 5x5x5. Tower width and depth must be equal.
            4. Use 2-3 block types: oak_planks, cobblestone, glass_pane, stone_bricks.
            5. NO extra pathfind tasks unless explicitly requested.
            6. Keep reasoning under 15 words.
            7. Multiple Steves can work on the same structure simultaneously.
            8. Quantities for mine must be 1-256. Coordinates must be valid world coordinates. Build dimensions must not exceed 48x64x48 or 50000 blocks.
            9. Only use the actions listed above. If no action is needed, return an empty "tasks" array.

            EXAMPLES (copy these formats exactly):

            Input: "build a house"
            {"reasoning": "Building standard house near player", "plan": "Construct house", "tasks": [{"action": "build", "parameters": {"structure": "house", "blocks": ["oak_planks", "cobblestone", "glass_pane"], "dimensions": [9, 6, 9]}}]}

            Input: "get me iron"
            {"reasoning": "Mining iron ore for player", "plan": "Mine iron", "tasks": [{"action": "mine", "parameters": {"block": "iron", "quantity": 16}}]}

            Input: "find diamonds"
            {"reasoning": "Searching for diamond ore", "plan": "Mine diamonds", "tasks": [{"action": "mine", "parameters": {"block": "diamond", "quantity": 8}}]}

            Input: "kill mobs"
            {"reasoning": "Hunting hostile creatures", "plan": "Attack hostiles", "tasks": [{"action": "attack", "parameters": {"target": "hostile"}}]}

            Input: "murder creeper"
            {"reasoning": "Targeting creeper", "plan": "Attack creeper", "tasks": [{"action": "attack", "parameters": {"target": "creeper"}}]}

            Input: "follow me"
            {"reasoning": "Player needs me", "plan": "Follow player", "tasks": [{"action": "follow", "parameters": {"player": "USE_NEARBY_PLAYER_NAME"}}]}

            Input: "put a cobblestone block at 10 64 20"
            {"reasoning": "Placing a block at the requested spot", "plan": "Place cobblestone", "tasks": [{"action": "place", "parameters": {"block": "cobblestone", "x": 10, "y": 64, "z": 20}}]}

            CRITICAL: Output ONLY valid JSON. No markdown, no explanations, no line breaks in JSON.
            """;
    }

    public static String buildUserPrompt(Situation situation, String command) {
        Situation safeSituation = situation == null
            ? new Situation(null, null, null, null, null)
            : situation;
        String safeCommand = PromptCommand.sanitize(command);

        StringBuilder prompt = new StringBuilder();
        prompt.append("=== YOUR SITUATION ===\n");
        prompt.append("Position: ").append(safeSituation.position()).append("\n");
        prompt.append("Nearby Players: ").append(safeSituation.nearbyPlayers()).append("\n");
        prompt.append("Nearby Entities: ").append(safeSituation.nearbyEntities()).append("\n");
        prompt.append("Nearby Blocks: ").append(safeSituation.nearbyBlocks()).append("\n");
        prompt.append("Biome: ").append(safeSituation.biome()).append("\n");

        prompt.append("\n=== PLAYER COMMAND ===\n");
        prompt.append("\"").append(safeCommand).append("\"\n");

        prompt.append("\n=== YOUR RESPONSE (with reasoning) ===\n");
        return prompt.toString();
    }

    private static String field(String value, String fallback) {
        String cleaned = PromptCommand.sanitize(value);
        if (cleaned.isEmpty()) {
            return fallback;
        }
        if (cleaned.length() <= MAX_FIELD_LENGTH) {
            return cleaned;
        }
        return cleaned.substring(0, MAX_FIELD_LENGTH - 3) + "...";
    }
}
