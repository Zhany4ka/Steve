package com.steve.ai.client;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ChatLogTest {

    @Test
    void rejectsNonPositiveCapacity() {
        assertThrows(IllegalArgumentException.class, () -> new ChatLog<String>(0));
        assertThrows(IllegalArgumentException.class, () -> new ChatLog<String>(-1));
        assertEquals(3, new ChatLog<String>(3).getMaxEntries());
    }

    @Test
    void keepsEntriesInInsertionOrder() {
        ChatLog<String> log = new ChatLog<>(5);
        log.add("first");
        log.add("second");
        log.add("third");
        assertEquals(List.of("first", "second", "third"), log.snapshot());
        assertEquals(3, log.size());
    }

    @Test
    void evictsOldestEntriesBeyondCapacity() {
        ChatLog<Integer> log = new ChatLog<>(3);
        for (int i = 1; i <= 5; i++) {
            log.add(i);
        }
        assertEquals(List.of(3, 4, 5), log.snapshot());
        assertEquals(3, log.size());
    }

    @Test
    void capacityOneKeepsNewestEntry() {
        ChatLog<String> log = new ChatLog<>(1);
        log.add("old");
        log.add("new");
        assertEquals(List.of("new"), log.snapshot());
    }

    @Test
    void snapshotIsImmutableAndDoesNotChangeWhenLogChanges() {
        ChatLog<String> log = new ChatLog<>(5);
        log.add("first");
        List<String> snapshot = log.snapshot();
        log.add("second");
        assertEquals(List.of("first"), snapshot);
        assertThrows(UnsupportedOperationException.class, () -> snapshot.add("third"));
    }

    @Test
    void clearRemovesAllEntries() {
        ChatLog<String> log = new ChatLog<>(5);
        log.add("first");
        log.clear();
        assertEquals(0, log.size());
        assertTrue(log.snapshot().isEmpty());
    }

    @Test
    void concurrentAppendsAndSnapshotsAreSafe() throws Exception {
        ChatLog<Integer> log = new ChatLog<>(10_000);
        int threads = 4;
        int perThread = 200;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<?>> futures = new ArrayList<>();
        try {
            for (int thread = 0; thread < threads; thread++) {
                final int worker = thread;
                futures.add(pool.submit(() -> {
                    start.await();
                    for (int i = 0; i < perThread; i++) {
                        log.add(worker * 1000 + i);
                        List<Integer> snapshot = log.snapshot();
                        assertTrue(snapshot.size() <= 10_000);
                    }
                    return null;
                }));
            }
            start.countDown();
            for (Future<?> future : futures) {
                future.get(20, TimeUnit.SECONDS);
            }
        } finally {
            pool.shutdownNow();
        }
        assertEquals(threads * perThread, log.size());
    }
}
