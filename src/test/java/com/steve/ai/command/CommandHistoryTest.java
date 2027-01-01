package com.steve.ai.command;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CommandHistoryTest {

    @Test
    void defaultCapacityIsFifty() {
        assertEquals(CommandHistory.DEFAULT_MAX_SIZE, new CommandHistory().getMaxSize());
        assertEquals(50, CommandHistory.DEFAULT_MAX_SIZE);
    }

    @Test
    void rejectsNonPositiveCapacity() {
        assertThrows(IllegalArgumentException.class, () -> new CommandHistory(0));
        assertThrows(IllegalArgumentException.class, () -> new CommandHistory(-5));
    }

    @Test
    void recordsTrimmedCommandsInOrder() {
        CommandHistory history = new CommandHistory();
        history.record("  build a house  ");
        history.record("mine iron");
        assertEquals(List.of("build a house", "mine iron"), history.snapshot());
        assertEquals(2, history.size());
    }

    @Test
    void ignoresNullBlankAndConsecutiveDuplicates() {
        CommandHistory history = new CommandHistory();
        history.record(null);
        history.record("");
        history.record("   ");
        history.record("mine iron");
        history.record("mine iron");
        history.record(" build a house ");
        history.record("build a house");
        history.record("mine iron");
        assertEquals(List.of("mine iron", "build a house", "mine iron"), history.snapshot());
    }

    @Test
    void evictsOldestEntriesBeyondCapacity() {
        CommandHistory history = new CommandHistory(3);
        history.record("one");
        history.record("two");
        history.record("three");
        history.record("four");
        assertEquals(List.of("two", "three", "four"), history.snapshot());
        assertEquals(3, history.size());
    }

    @Test
    void previousStartsAtNewestAndSaturatesAtOldest() {
        CommandHistory history = new CommandHistory();
        assertNull(history.previous());
        history.record("one");
        history.record("two");
        history.record("three");
        assertEquals("three", history.previous());
        assertEquals("two", history.previous());
        assertEquals("one", history.previous());
        assertEquals("one", history.previous());
    }

    @Test
    void nextWalksForwardAndClearsAfterNewest() {
        CommandHistory history = new CommandHistory();
        history.record("one");
        history.record("two");
        history.record("three");
        assertNull(history.next());

        history.previous(); // three
        history.previous(); // two
        assertEquals("three", history.next());
        assertEquals("", history.next());
        assertNull(history.next());

        // After passing the newest entry, previous() starts from the newest again.
        assertEquals("three", history.previous());
    }

    @Test
    void nextReturnsEmptyAfterNewestWithoutPriorNavigation() {
        CommandHistory history = new CommandHistory();
        history.record("only");
        assertEquals("only", history.previous());
        assertEquals("", history.next());
        assertNull(history.next());
    }

    @Test
    void resetStopsBrowsing() {
        CommandHistory history = new CommandHistory();
        history.record("one");
        history.record("two");
        history.previous(); // two
        history.previous(); // one
        history.reset();
        assertNull(history.next());
        assertEquals("two", history.previous());
    }

    @Test
    void recordingResetsNavigation() {
        CommandHistory history = new CommandHistory();
        history.record("one");
        history.record("two");
        history.previous(); // two
        history.previous(); // one
        history.record("three");
        assertEquals("three", history.previous());
    }

    @Test
    void capacityOneStillNavigates() {
        CommandHistory history = new CommandHistory(1);
        history.record("one");
        history.record("two");
        assertEquals(List.of("two"), history.snapshot());
        assertEquals("two", history.previous());
        assertEquals("two", history.previous());
        assertEquals("", history.next());
    }

    @Test
    void snapshotIsImmutableAndIndependent() {
        CommandHistory history = new CommandHistory();
        history.record("one");
        List<String> snapshot = history.snapshot();
        history.record("two");
        assertEquals(List.of("one"), snapshot);
        assertThrows(UnsupportedOperationException.class, () -> snapshot.add("three"));
    }

    @Test
    void emptyHistoryHasNoNavigation() {
        CommandHistory history = new CommandHistory();
        assertTrue(history.snapshot().isEmpty());
        assertNull(history.previous());
        assertNull(history.next());
    }
}
