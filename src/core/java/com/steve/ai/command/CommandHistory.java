package com.steve.ai.command;

import java.util.ArrayList;
import java.util.List;

/**
 * Bounded, navigable history of commands typed in the GUI.
 *
 * <p>The GUI previously kept a list and an index inline. This class makes the
 * arrow-key behaviour testable: {@link #previous()} walks toward older entries
 * and saturates at the oldest, {@link #next()} walks toward newer entries and
 * returns an empty string after passing the newest (meaning "clear the input"),
 * while a null result means navigation was not active.</p>
 */
public final class CommandHistory {
    public static final int DEFAULT_MAX_SIZE = 50;

    private final int maxSize;
    private final List<String> entries = new ArrayList<>();
    private int index = -1;

    public CommandHistory() {
        this(DEFAULT_MAX_SIZE);
    }

    public CommandHistory(int maxSize) {
        if (maxSize < 1) {
            throw new IllegalArgumentException("maxSize must be at least 1");
        }
        this.maxSize = maxSize;
    }

    /**
     * Records a non-blank command, trimming it and skipping a consecutive
     * duplicate. Any active navigation is reset.
     */
    public void record(String command) {
        index = -1;
        if (command == null) {
            return;
        }
        String normalized = command.strip();
        if (normalized.isEmpty()) {
            return;
        }
        if (!entries.isEmpty() && entries.get(entries.size() - 1).equals(normalized)) {
            return;
        }
        entries.add(normalized);
        while (entries.size() > maxSize) {
            entries.remove(0);
        }
    }

    /**
     * Moves to the previous (older) entry, or returns null when history is empty.
     * Repeated calls at the oldest entry keep returning that entry.
     */
    public String previous() {
        if (entries.isEmpty()) {
            return null;
        }
        if (index == -1) {
            index = entries.size() - 1;
        } else if (index > 0) {
            index--;
        }
        return entries.get(index);
    }

    /**
     * Moves to the next (newer) entry. Returns null when not browsing, the
     * newer entry while one exists, or an empty string after the newest entry
     * (the caller should clear its input field).
     */
    public String next() {
        if (index == -1) {
            return null;
        }
        if (index < entries.size() - 1) {
            index++;
            return entries.get(index);
        }
        index = -1;
        return "";
    }

    /** Stops browsing without changing stored entries. */
    public void reset() {
        index = -1;
    }

    /** Immutable snapshot in chronological order. */
    public List<String> snapshot() {
        return List.copyOf(entries);
    }

    public int size() {
        return entries.size();
    }

    public int getMaxSize() {
        return maxSize;
    }
}
