package com.steve.ai.agent;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Bounded conversation history for a Steve agent, with a vector index of past
 * lines for relevance search.
 */
public class ConversationalMemory {
    private final List<ChatMessage> messages;
    private final int maxTokens;
    private final VectorStore vectorStore;

    public ConversationalMemory(int maxTokens) {
        if (maxTokens <= 0) {
            throw new IllegalArgumentException("maxTokens must be positive");
        }
        this.messages = new ArrayList<>();
        this.maxTokens = maxTokens;
        this.vectorStore = new VectorStore(384);
    }

    public int getMaxTokens() {
        return maxTokens;
    }

    public void addUserMessage(String content) {
        addMessage("user", content);
    }

    public void addAssistantMessage(String content) {
        addMessage("assistant", content);
    }

    private void addMessage(String role, String content) {
        if (content == null) {
            throw new IllegalArgumentException("content must not be null");
        }
        ChatMessage message = new ChatMessage(role, content, System.currentTimeMillis());
        messages.add(message);
        vectorStore.addText(content, Map.of(
            "role", role,
            "timestamp", message.timestamp
        ));
    }

    /**
     * Returns a snapshot of up to {@code count} newest messages. A non-positive
     * count yields an empty list.
     */
    public List<ChatMessage> getRecentMessages(int count) {
        if (count <= 0 || messages.isEmpty()) {
            return List.of();
        }
        int start = Math.max(0, messages.size() - count);
        return List.copyOf(messages.subList(start, messages.size()));
    }

    public List<VectorStore.EmbeddingEntry> searchRelevantMemories(String query, int k) {
        return vectorStore.similaritySearch(query, k);
    }

    public String formatMessages() {
        StringBuilder formatted = new StringBuilder();
        for (ChatMessage message : messages) {
            formatted.append(message.role)
                    .append(": ")
                    .append(message.content)
                    .append("\n");
        }
        return formatted.toString();
    }

    public void clear() {
        messages.clear();
    }

    public static class ChatMessage {
        public final String role;
        public final String content;
        public final long timestamp;

        public ChatMessage(String role, String content, long timestamp) {
            this.role = role;
            this.content = content;
            this.timestamp = timestamp;
        }
    }
}
