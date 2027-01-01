package com.steve.ai.agent;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Lightweight in-memory memory index with deterministic lexical embeddings.
 *
 * <p>Each text is represented by a unit-length feature-hashed bag of its
 * content words and adjacent word pairs. Texts that share words therefore have
 * a positive cosine similarity, which is a real (if simple) relevance signal
 * suitable for recalling earlier conversation lines. Empty or stop-word-only
 * texts map to a zero vector and never match a query.</p>
 */
public class VectorStore {
    public static final int MIN_DIMENSIONS = 1;
    public static final int MAX_DIMENSIONS = 4096;
    public static final int DEFAULT_MAX_ENTRIES = 10_000;
    static final float UNIGRAM_WEIGHT = 1.0f;
    static final float BIGRAM_WEIGHT = 0.75f;

    private final Map<String, EmbeddingEntry> store;
    private final int dimensions;
    private final int maxEntries;

    public VectorStore(int dimensions) {
        this(dimensions, DEFAULT_MAX_ENTRIES);
    }

    public VectorStore(int dimensions, int maxEntries) {
        if (dimensions < MIN_DIMENSIONS || dimensions > MAX_DIMENSIONS) {
            throw new IllegalArgumentException(
                "dimensions must be between " + MIN_DIMENSIONS + " and " + MAX_DIMENSIONS);
        }
        if (maxEntries < 1) {
            throw new IllegalArgumentException("maxEntries must be at least 1");
        }
        this.dimensions = dimensions;
        this.maxEntries = maxEntries;
        // Insertion order gives a stable tie-break for equally similar entries.
        this.store = new LinkedHashMap<>();
    }

    public int getDimensions() {
        return dimensions;
    }

    public int getMaxEntries() {
        return maxEntries;
    }

    /**
     * Adds a text with optional metadata and returns the generated entry id.
     *
     * @param text text to index, must not be null
     * @param metadata metadata copied into an unmodifiable map; null means empty
     */
    public synchronized String addText(String text, Map<String, Object> metadata) {
        if (text == null) {
            throw new IllegalArgumentException("text must not be null");
        }
        String id = UUID.randomUUID().toString();
        float[] embedding = generateEmbedding(text);
        EmbeddingEntry entry = new EmbeddingEntry(id, text, embedding, metadata == null ? Map.of() : metadata);
        store.put(id, entry);
        evictOldestBeyondLimit();
        return id;
    }

    private void evictOldestBeyondLimit() {
        Iterator<Map.Entry<String, EmbeddingEntry>> iterator = store.entrySet().iterator();
        while (store.size() > maxEntries && iterator.hasNext()) {
            iterator.next();
            iterator.remove();
        }
    }

    /**
     * Returns up to {@code k} entries with a positive cosine similarity, ordered
     * by descending similarity. Null, blank, stop-word-only queries and
     * non-positive {@code k} return an empty list.
     */
    public synchronized List<EmbeddingEntry> similaritySearch(String query, int k) {
        return similaritySearch(query, k, 0.0);
    }

    /**
     * Like {@link #similaritySearch(String, int)} but also requires a minimum
     * similarity in {@code [0.0, 1.0]}. Entries scoring exactly zero never match.
     */
    public synchronized List<EmbeddingEntry> similaritySearch(String query, int k, double minSimilarity) {
        if (!Double.isFinite(minSimilarity) || minSimilarity < 0.0 || minSimilarity > 1.0) {
            throw new IllegalArgumentException("minSimilarity must be between 0.0 and 1.0");
        }
        if (k <= 0 || query == null || query.isBlank() || store.isEmpty()) {
            return List.of();
        }
        float[] queryEmbedding = generateEmbedding(query);
        if (magnitude(queryEmbedding) == 0f) {
            return List.of();
        }

        List<Scored> scored = new ArrayList<>(store.size());
        int insertionOrder = 0;
        for (EmbeddingEntry entry : store.values()) {
            scored.add(new Scored(entry, cosineSimilarity(entry.embedding, queryEmbedding), insertionOrder++));
        }
        scored.sort((left, right) -> {
            int byScore = Float.compare(right.score, left.score);
            return byScore != 0 ? byScore : Integer.compare(left.order, right.order);
        });

        List<EmbeddingEntry> results = new ArrayList<>(Math.min(k, scored.size()));
        for (Scored candidate : scored) {
            if (results.size() >= k) {
                break;
            }
            if (candidate.score > 0.0f && candidate.score >= minSimilarity) {
                results.add(candidate.entry);
            }
        }
        return results;
    }

    public synchronized int size() {
        return store.size();
    }

    public synchronized boolean isEmpty() {
        return store.isEmpty();
    }

    public synchronized EmbeddingEntry get(String id) {
        return id == null ? null : store.get(id);
    }

    public synchronized boolean remove(String id) {
        return id != null && store.remove(id) != null;
    }

    public synchronized void clear() {
        store.clear();
    }

    private float[] generateEmbedding(String text) {
        float[] vector = new float[dimensions];
        List<String> tokens = TextTokenizer.contentTokens(text);
        if (tokens.isEmpty()) {
            return vector;
        }
        for (String token : tokens) {
            addFeature(vector, "u:" + token, UNIGRAM_WEIGHT);
        }
        for (String bigram : TextTokenizer.bigrams(tokens)) {
            addFeature(vector, "b:" + bigram, BIGRAM_WEIGHT);
        }
        return normalize(vector);
    }

    private static void addFeature(float[] vector, String feature, float weight) {
        long hash = fnv1a64(feature);
        int index = (int) Math.floorMod(hash >>> 1, (long) vector.length);
        float sign = (hash & 1L) == 0L ? 1.0f : -1.0f;
        vector[index] += sign * weight;
    }

    /**
     * FNV-1a over UTF-8 bytes: stable across JVM runs and independent of String.hashCode.
     */
    static long fnv1a64(String text) {
        long hash = 0xcbf29ce484222325L;
        for (byte b : text.getBytes(StandardCharsets.UTF_8)) {
            hash ^= (b & 0xffL);
            hash *= 0x100000001b3L;
        }
        return hash;
    }

    private static float[] normalize(float[] vector) {
        double sumOfSquares = 0.0;
        for (float value : vector) {
            sumOfSquares += (double) value * value;
        }
        float magnitude = (float) Math.sqrt(sumOfSquares);
        if (magnitude == 0.0f || !Float.isFinite(magnitude)) {
            // An empty feature set or a fully cancelled hash stays a zero vector, never NaN.
            return vector;
        }
        float[] normalized = new float[vector.length];
        for (int i = 0; i < vector.length; i++) {
            normalized[i] = vector[i] / magnitude;
        }
        return normalized;
    }

    private static float magnitude(float[] vector) {
        double sumOfSquares = 0.0;
        for (float value : vector) {
            sumOfSquares += (double) value * value;
        }
        return (float) Math.sqrt(sumOfSquares);
    }

    private static float cosineSimilarity(float[] left, float[] right) {
        if (left.length != right.length) {
            return 0.0f;
        }
        float dotProduct = 0.0f;
        for (int i = 0; i < left.length; i++) {
            dotProduct += left[i] * right[i];
        }
        return Math.max(-1.0f, Math.min(1.0f, dotProduct));
    }

    private record Scored(EmbeddingEntry entry, float score, int order) {
    }

    public static class EmbeddingEntry {
        public final String id;
        public final String text;
        public final float[] embedding;
        public final Map<String, Object> metadata;

        public EmbeddingEntry(String id, String text, float[] embedding, Map<String, Object> metadata) {
            this.id = id;
            this.text = text;
            this.embedding = embedding == null ? new float[0] : embedding.clone();
            this.metadata = metadata == null
                ? Map.of()
                : Collections.unmodifiableMap(new LinkedHashMap<>(metadata));
        }
    }
}
