package com.steve.ai.util;

import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Turns a model-supplied block or item name into a validated resource location.
 *
 * <p>Models answer with names like "iron", "Iron Ore" or "minecraft:stone".
 * The resolver lower-cases, turns whitespace into underscores, expands the
 * resource aliases the prompt advertises and validates the namespace/path
 * syntax before the string reaches {@code ResourceLocation}. Invalid input is
 * rejected instead of throwing during action startup.</p>
 */
public final class BlockNameResolver {
    public static final int MAX_NAMESPACE_LENGTH = 64;
    public static final int MAX_PATH_LENGTH = 256;

    private static final Pattern NAMESPACE = Pattern.compile("[a-z0-9_.-]+");
    private static final Pattern PATH = Pattern.compile("[a-z0-9/._-]+");

    /** Resource names advertised by the prompt mapped to their actual block ids. */
    private static final Map<String, String> ALIASES = Map.ofEntries(
        Map.entry("iron", "iron_ore"),
        Map.entry("diamond", "diamond_ore"),
        Map.entry("coal", "coal_ore"),
        Map.entry("gold", "gold_ore"),
        Map.entry("copper", "copper_ore"),
        Map.entry("redstone", "redstone_ore"),
        Map.entry("lapis", "lapis_ore"),
        Map.entry("emerald", "emerald_ore"),
        Map.entry("wood", "oak_log"),
        Map.entry("log", "oak_log"),
        Map.entry("cobble", "cobblestone")
    );

    private BlockNameResolver() {
    }

    /**
     * Returns the full resource location, or empty when the name is blank or
     * malformed.
     */
    public static Optional<String> resolve(String requestedName) {
        if (requestedName == null) {
            return Optional.empty();
        }
        String normalized = requestedName.strip().toLowerCase(java.util.Locale.ROOT)
            .replaceAll("\\s+", "_");
        if (normalized.isEmpty()) {
            return Optional.empty();
        }

        String namespace;
        String path;
        int colon = normalized.indexOf(':');
        if (colon >= 0) {
            if (colon != normalized.lastIndexOf(':')) {
                return Optional.empty();
            }
            namespace = normalized.substring(0, colon);
            path = normalized.substring(colon + 1);
        } else {
            String alias = ALIASES.get(normalized);
            namespace = "minecraft";
            path = alias != null ? alias : normalized;
        }

        if (!isValidNamespace(namespace) || !isValidPath(path)) {
            return Optional.empty();
        }
        return Optional.of(namespace + ":" + path);
    }

    public static boolean isValidResourceLocation(String resourceLocation) {
        if (resourceLocation == null) {
            return false;
        }
        int colon = resourceLocation.indexOf(':');
        return colon > 0 && colon == resourceLocation.lastIndexOf(':')
            && isValidNamespace(resourceLocation.substring(0, colon))
            && isValidPath(resourceLocation.substring(colon + 1));
    }

    private static boolean isValidNamespace(String namespace) {
        return !namespace.isEmpty() && namespace.length() <= MAX_NAMESPACE_LENGTH
            && NAMESPACE.matcher(namespace).matches();
    }

    private static boolean isValidPath(String path) {
        return !path.isEmpty() && path.length() <= MAX_PATH_LENGTH
            && PATH.matcher(path).matches()
            && !path.contains("..")
            && !path.startsWith("/")
            && !path.endsWith("/")
            && !path.contains("//");
    }
}
