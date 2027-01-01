package com.steve.ai.ai;

import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Validation and comparison rules for structure template names.
 *
 * <p>Structure names come from model output and are used as file names under
 * {@code structures/}. Path separators, dots, drive markers and control
 * characters must never reach {@code new File(...)}, otherwise a crafted task
 * could read NBT files outside the structures directory. Letters from any
 * script, digits, spaces, underscores and hyphens are accepted.</p>
 */
public final class StructureNameRules {
    public static final int MAX_NAME_LENGTH = 64;
    private static final Pattern ALLOWED = Pattern.compile("[\\p{L}\\p{N} _-]+");

    private StructureNameRules() {
    }

    public static boolean isValid(String name) {
        return problem(name).isEmpty();
    }

    /**
     * Returns a user-facing reason when the name is unusable, otherwise empty.
     * The reason never echoes the rejected value.
     */
    public static Optional<String> problem(String name) {
        if (name == null || name.isBlank()) {
            return Optional.of("structure name must not be blank");
        }
        if (!name.equals(name.strip())) {
            return Optional.of("structure name must not start or end with whitespace");
        }
        if (name.length() > MAX_NAME_LENGTH) {
            return Optional.of("structure name must be at most " + MAX_NAME_LENGTH + " characters");
        }
        if (!ALLOWED.matcher(name).matches()) {
            return Optional.of("structure name may only contain letters, digits, spaces, '_' and '-'");
        }
        return Optional.empty();
    }

    /**
     * Trims, lower-cases and collapses internal whitespace to single spaces.
     */
    public static String normalize(String name) {
        if (name == null) {
            return "";
        }
        return name.strip().toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
    }

    /**
     * File-system comparison key: lower-case with spaces and underscores removed.
     * "Old House", "old_house" and "OldHouse" all compact to "oldhouse".
     */
    public static String compact(String name) {
        return normalize(name).replace(" ", "").replace("_", "");
    }

    /**
     * Removes a trailing {@code .nbt} suffix (case-insensitive).
     */
    public static String displayName(String fileName) {
        if (fileName == null) {
            return "";
        }
        if (fileName.length() >= 4 && fileName.regionMatches(true, fileName.length() - 4, ".nbt", 0, 4)) {
            return fileName.substring(0, fileName.length() - 4);
        }
        return fileName;
    }

    /**
     * Whether a candidate template file (with or without {@code .nbt}) matches the
     * requested structure using the loader's fuzzy comparison.
     */
    public static boolean matchesTemplateFile(String fileName, String requestedName) {
        if (fileName == null || requestedName == null) {
            return false;
        }
        String requested = compact(requestedName);
        return !requested.isEmpty() && compact(displayName(fileName)).equals(requested);
    }

    /**
     * Resource-path form used for Minecraft's template manager lookup.
     */
    public static String resourcePath(String name) {
        return normalize(name).replace(' ', '_');
    }
}
