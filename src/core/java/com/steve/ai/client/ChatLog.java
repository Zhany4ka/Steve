package com.steve.ai.client;

import java.util.ArrayList;
import java.util.List;

/**
 * Thread-safe, bounded message log for the chat panel.
 *
 * <p>Agent status lines are appended from the integrated server thread while
 * the client thread renders. The log keeps at most {@code maxEntries} newest
 * entries and hands out immutable snapshots for rendering.</p>
 */
public final class ChatLog<T> {
    private final int maxEntries;
    private final List<T> entries = new ArrayList<>();

    public ChatLog(int maxEntries) {
        if (maxEntries < 1) {
            throw new IllegalArgumentException("maxEntries must be at least 1");
        }
        this.maxEntries = maxEntries;
    }

    public int getMaxEntries() {
        return maxEntries;
    }

    /**
     * Appends an entry and evicts the oldest entries beyond the capacity.
     */
    public synchronized void add(T entry) {
        entries.add(entry);
        while (entries.size() > maxEntries) {
            entries.remove(0);
        }
    }

    /**
     * Immutable snapshot in oldest-to-newest order, safe to iterate while other
     * threads append.
     */
    public synchronized List<T> snapshot() {
        return List.copyOf(entries);
    }

    public synchronized int size() {
        return entries.size();
    }

    public synchronized void clear() {
        entries.clear();
    }
}
