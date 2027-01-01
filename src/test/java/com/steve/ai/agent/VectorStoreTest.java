package com.steve.ai.agent;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VectorStoreTest {

    private static float dot(float[] left, float[] right) {
        float sum = 0f;
        for (int i = 0; i < left.length; i++) {
            sum += left[i] * right[i];
        }
        return sum;
    }

    @Test
    void rejectsInvalidDimensions() {
        assertThrows(IllegalArgumentException.class, () -> new VectorStore(0));
        assertThrows(IllegalArgumentException.class, () -> new VectorStore(-5));
        assertThrows(IllegalArgumentException.class, () -> new VectorStore(VectorStore.MAX_DIMENSIONS + 1));
    }

    @Test
    void acceptsBoundaryDimensions() {
        assertEquals(1, new VectorStore(1).getDimensions());
        assertEquals(VectorStore.MAX_DIMENSIONS, new VectorStore(VectorStore.MAX_DIMENSIONS).getDimensions());
    }

    @Test
    void addTextReturnsIdAndStoresEntry() {
        VectorStore store = new VectorStore(16);
        String id = store.addText("mine iron ore", Map.of("role", "user"));
        List<VectorStore.EmbeddingEntry> results = store.similaritySearch("mine iron ore", 1);
        assertEquals(1, results.size());
        assertEquals(id, results.get(0).id);
        assertEquals("mine iron ore", results.get(0).text);
        assertEquals("user", results.get(0).metadata.get("role"));
    }

    @Test
    void addTextRejectsNullText() {
        assertThrows(IllegalArgumentException.class, () -> new VectorStore(8).addText(null, Map.of()));
    }

    @Test
    void nullMetadataBecomesEmptyMap() {
        VectorStore store = new VectorStore(8);
        store.addText("iron", null);
        assertEquals(Map.of(), store.similaritySearch("iron", 1).get(0).metadata);
    }

    @Test
    void identicalTextHasUnitCosineSimilarity() {
        VectorStore store = new VectorStore(64);
        String id = store.addText("follow the player through the forest", Map.of());
        float[] embedding = store.similaritySearch("follow the player through the forest", 1).get(0).embedding;
        assertEquals(1.0f, dot(embedding, embedding), 1e-4f);
        assertEquals(id, store.similaritySearch("follow the player through the forest", 1).get(0).id);
    }

    @Test
    void relatedMemoryRanksAboveUnrelatedMemory() {
        VectorStore store = new VectorStore(384);
        store.addText("build a wooden house near the player", Map.of());
        String relatedId = store.addText("mine iron ore in the cave", Map.of());
        store.addText("diamonds spawn deep underground", Map.of());

        List<VectorStore.EmbeddingEntry> results = store.similaritySearch("mine iron ore", 3);
        // Unrelated memories score zero and are not returned.
        assertEquals(1, results.size());
        assertEquals(relatedId, results.get(0).id);
        assertEquals("mine iron ore in the cave", results.get(0).text);
    }

    @Test
    void blankAndNullQueriesReturnEmpty() {
        VectorStore store = new VectorStore(16);
        store.addText("mine iron", Map.of());
        assertEquals(List.of(), store.similaritySearch(null, 3));
        assertEquals(List.of(), store.similaritySearch("", 3));
        assertEquals(List.of(), store.similaritySearch("   ", 3));
    }

    @Test
    void stopWordOnlyQueryReturnsEmpty() {
        VectorStore store = new VectorStore(16);
        store.addText("mine iron", Map.of());
        assertEquals(List.of(), store.similaritySearch("the and of", 3));
    }

    @Test
    void stopWordOnlyTextHasZeroEmbeddingAndNeverMatches() {
        VectorStore store = new VectorStore(16);
        String id = store.addText("the and of to", Map.of());
        assertEquals(1, store.size());
        for (float value : store.get(id).embedding) {
            assertEquals(0.0f, value, 0.0f);
        }
        assertTrue(store.similaritySearch("mine iron", 5).isEmpty());
        assertTrue(store.similaritySearch("the and of", 5).isEmpty());
    }

    @Test
    void emptyStoreAndNonPositiveKLimitResults() {
        VectorStore empty = new VectorStore(16);
        assertEquals(List.of(), empty.similaritySearch("iron", 3));

        VectorStore store = new VectorStore(16);
        store.addText("mine iron ore", Map.of());
        store.addText("mine iron ingots", Map.of());
        assertEquals(List.of(), store.similaritySearch("iron", 0));
        assertEquals(List.of(), store.similaritySearch("iron", -2));
        assertEquals(1, store.similaritySearch("iron", 1).size());
        assertEquals(2, store.similaritySearch("iron", 100).size());
    }

    @Test
    void duplicateTextsAreBothRetainedAndReturned() {
        VectorStore store = new VectorStore(32);
        String first = store.addText("mine iron ore", Map.of("n", 1));
        String second = store.addText("mine iron ore", Map.of("n", 2));
        assertFalse(first.equals(second));
        List<String> ids = store.similaritySearch("mine iron ore", 2).stream().map(e -> e.id).toList();
        assertTrue(ids.contains(first));
        assertTrue(ids.contains(second));
    }

    @Test
    void embeddingsAreDeterministicAcrossStoresAndFinite() {
        String text = "Построй дом из até 20 блоков!";
        VectorStore first = new VectorStore(128);
        VectorStore second = new VectorStore(128);
        first.addText(text, Map.of());
        second.addText(text, Map.of());
        float[] left = first.similaritySearch(text, 1).get(0).embedding;
        float[] right = second.similaritySearch(text, 1).get(0).embedding;
        assertEquals(left.length, right.length);
        for (int i = 0; i < left.length; i++) {
            assertTrue(Float.isFinite(left[i]));
            assertEquals(left[i], right[i], 0.0f);
        }
        assertEquals(1.0f, dot(left, right), 1e-4f);
    }

    @Test
    void fnvHashIsStableAndDistinguishesInputs() {
        assertEquals(VectorStore.fnv1a64("iron"), VectorStore.fnv1a64("iron"));
        assertTrue(VectorStore.fnv1a64("iron") != VectorStore.fnv1a64("irox"));
        assertTrue(VectorStore.fnv1a64("привет") != VectorStore.fnv1a64("привет!"));
    }

    @Test
    void metadataIsDefensivelyCopiedAndUnmodifiable() {
        VectorStore store = new VectorStore(8);
        Map<String, Object> source = new HashMap<>();
        source.put("role", "user");
        store.addText("iron", source);
        source.put("role", "changed");
        source.put("extra", "value");

        VectorStore.EmbeddingEntry entry = store.similaritySearch("iron", 1).get(0);
        assertEquals("user", entry.metadata.get("role"));
        assertFalse(entry.metadata.containsKey("extra"));
        assertThrows(UnsupportedOperationException.class, () -> entry.metadata.put("x", "y"));
    }

    @Test
    void embeddingEntryCopiesArraysAndHandlesNulls() {
        float[] source = {1f, 0f};
        VectorStore.EmbeddingEntry entry = new VectorStore.EmbeddingEntry("id", "text", source, null);
        source[0] = 99f;
        assertEquals(1f, entry.embedding[0], 0f);
        assertEquals(Map.of(), entry.metadata);

        VectorStore.EmbeddingEntry empty = new VectorStore.EmbeddingEntry("id", "text", null, Map.of());
        assertNotNull(empty.embedding);
        assertEquals(0, empty.embedding.length);
    }

    @Test
    void resultOrderIsDeterministicForRepeatedSearches() {
        VectorStore store = new VectorStore(64);
        for (int i = 0; i < 20; i++) {
            store.addText("mine iron ore number " + i, Map.of("n", i));
        }
        List<String> first = store.similaritySearch("mine iron ore", 5).stream().map(e -> e.id).toList();
        List<String> second = store.similaritySearch("mine iron ore", 5).stream().map(e -> e.id).toList();
        assertEquals(first, second);
    }

    @Test
    void veryLongTextsAndQueriesAreBoundedAndSafe() {
        VectorStore store = new VectorStore(32);
        String longText = "iron ".repeat(TextTokenizer.MAX_TOKENS + 100);
        store.addText(longText, Map.of());
        List<VectorStore.EmbeddingEntry> results = store.similaritySearch(longText, 1);
        assertEquals(1, results.size());
        for (float value : results.get(0).embedding) {
            assertTrue(Float.isFinite(value));
        }
    }

    @Test
    void equalScoresKeepInsertionOrder() {
        VectorStore store = new VectorStore(64);
        String first = store.addText("mine iron ore", Map.of());
        String second = store.addText("mine iron ore", Map.of());
        String third = store.addText("mine iron ore", Map.of());
        List<String> ids = store.similaritySearch("mine iron ore", 3).stream().map(e -> e.id).toList();
        assertEquals(List.of(first, second, third), ids);
    }

    @Test
    void entriesCanBeLookedUpRemovedAndCleared() {
        VectorStore store = new VectorStore(32);
        String id = store.addText("mine iron", Map.of("k", "v"));
        assertFalse(store.isEmpty());
        assertEquals(1, store.size());
        assertNotNull(store.get(id));
        assertEquals("mine iron", store.get(id).text);
        assertNull(store.get("missing"));
        assertNull(store.get(null));

        assertTrue(store.remove(id));
        assertFalse(store.remove(id));
        assertTrue(store.isEmpty());
        assertEquals(0, store.size());

        String second = store.addText("mine coal", Map.of());
        store.clear();
        assertEquals(0, store.size());
        assertNull(store.get(second));
        assertTrue(store.similaritySearch("mine coal", 3).isEmpty());
    }

    @Test
    void concurrentAddsAndSearchesAreSafe() throws Exception {
        VectorStore store = new VectorStore(64);
        int threads = 6;
        int perThread = 100;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<?>> futures = new ArrayList<>();
        try {
            for (int thread = 0; thread < threads; thread++) {
                final int worker = thread;
                futures.add(pool.submit(() -> {
                    start.await();
                    for (int item = 0; item < perThread; item++) {
                        store.addText("mine iron ore worker " + worker + " item " + item, Map.of("worker", worker));
                        store.similaritySearch("mine iron ore", 3);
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
        assertEquals(threads * perThread, store.size());
    }

    @Test
    void rejectsNonPositiveMaxEntries() {
        assertThrows(IllegalArgumentException.class, () -> new VectorStore(16, 0));
        assertThrows(IllegalArgumentException.class, () -> new VectorStore(16, -1));
        assertEquals(VectorStore.DEFAULT_MAX_ENTRIES, new VectorStore(16).getMaxEntries());
        assertEquals(3, new VectorStore(16, 3).getMaxEntries());
    }

    @Test
    void evictsOldestEntriesWhenLimitIsReached() {
        VectorStore store = new VectorStore(32, 3);
        String first = store.addText("alpha old memory", Map.of("n", 1));
        String second = store.addText("beta old memory", Map.of("n", 2));
        String third = store.addText("mine iron ore", Map.of("n", 3));
        assertEquals(3, store.size());

        String fourth = store.addText("mine iron ore two", Map.of("n", 4));
        assertEquals(3, store.size());
        assertNull(store.get(first));
        assertNotNull(store.get(second));
        assertNotNull(store.get(third));
        assertNotNull(store.get(fourth));

        String fifth = store.addText("mine iron ore three", Map.of("n", 5));
        assertEquals(3, store.size());
        assertNull(store.get(second));
        assertNotNull(store.get(third));
        assertNotNull(store.get(fourth));
        assertNotNull(store.get(fifth));
    }

    @Test
    void evictedEntriesNoLongerAppearInSearchResults() {
        VectorStore store = new VectorStore(32, 2);
        String oldId = store.addText("old rare keyword", Map.of());
        store.addText("mine iron ore", Map.of());
        store.addText("mine iron ingots", Map.of());
        assertEquals(2, store.size());
        List<String> ids = store.similaritySearch("mine iron ore", 10).stream().map(e -> e.id).toList();
        assertFalse(ids.contains(oldId));
        assertEquals(2, ids.size());
    }

    @Test
    void minimumSimilarityFiltersWeakMatches() {
        VectorStore store = new VectorStore(384);
        String strong = store.addText("mine iron ore", Map.of());
        String weak = store.addText("mine coal", Map.of());

        List<String> defaultIds = store.similaritySearch("mine iron ore", 5).stream().map(e -> e.id).toList();
        assertEquals(strong, defaultIds.get(0));
        assertTrue(defaultIds.contains(weak));

        List<String> strictIds = store.similaritySearch("mine iron ore", 5, 0.5)
            .stream().map(e -> e.id).toList();
        assertEquals(List.of(strong), strictIds);

        List<String> veryStrictIds = store.similaritySearch("mine iron ore", 5, 0.99)
            .stream().map(e -> e.id).toList();
        assertEquals(List.of(strong), veryStrictIds);
    }

    @Test
    void minimumSimilarityMustBeInRange() {
        VectorStore store = new VectorStore(32);
        store.addText("mine iron ore", Map.of());
        assertThrows(IllegalArgumentException.class, () -> store.similaritySearch("mine iron", 3, -0.01));
        assertThrows(IllegalArgumentException.class, () -> store.similaritySearch("mine iron", 3, 1.01));
        assertThrows(IllegalArgumentException.class, () -> store.similaritySearch("mine iron", 3, Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> store.similaritySearch("mine iron", 3, Double.POSITIVE_INFINITY));
        assertEquals(1, store.similaritySearch("mine iron ore", 3, 0.0).size());
    }
}
