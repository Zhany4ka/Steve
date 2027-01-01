package com.steve.ai.agent;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Bounded conversation history for a Steve agent, with a vector index of past
 * lines for relevance search.
 */
public class ConversationalMemory {
    private static final int MESSAGE_OVERHEAD_TOKENS = 4;

    private final List<ChatMessage> messages;
    private final int maxTokens;
    private final VectorStore vectorStore;
    private int trimmedMessageCount;

    public ConversationalMemory(int maxTokens) {
        if (maxTokens <= 0) {
            throw new IllegalArgumentException("maxTokens must be positive");
        }
        this.messages = new ArrayList<>();
        this.maxTokens = maxTokens;
        this.vectorStore = new VectorStore(384);
    }

    public synchronized int getMaxTokens() {
        return maxTokens;
    }

    public synchronized void addUserMessage(String content) {
        addMessage("user", content);
    }

    public synchronized void addAssistantMessage(String content) {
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
        trimToBudget();
    }

    /**
     * Drops oldest messages until the estimated token count fits the budget.
     * The newest message is always kept, even if it alone exceeds the budget,
     * because discarding the current turn loses the user's request.
     */
    private void trimToBudget() {
        int total = getEstimatedTokenCount();
        while (total > maxTokens && messages.size() > 1) {
            ChatMessage removed = messages.remove(0);
            total -= estimateMessageTokens(removed);
            trimmedMessageCount++;
        }
    }

    /**
     * Rough token estimate: one token per four Unicode code points, with a small
     * fixed overhead per message for the role and separators.
     */
    public static int estimateTokens(String content) {
        if (content == null || content.isEmpty()) {
            return 0;
        }
        int codePoints = content.codePointCount(0, content.length());
        return Math.max(1, (codePoints + 3) / 4);
    }

    private static int estimateMessageTokens(ChatMessage message) {
        return MESSAGE_OVERHEAD_TOKENS + estimateTokens(message.content);
    }

    public synchronized int getMessageCount() {
        return messages.size();
    }

    public synchronized int getTrimmedMessageCount() {
        return trimmedMessageCount;
    }

    /**
     * Estimated tokens currently occupied by the retained conversation window.
     */
    public synchronized int getEstimatedTokenCount() {
        int total = 0;
        for (ChatMessage message : messages) {
            total += estimateMessageTokens(message);
        }
        return total;
    }

    /**
     * Returns a snapshot of up to {@code count} newest messages. A non-positive
     * count yields an empty list.
     */
    public synchronized List<ChatMessage> getRecentMessages(int count) {
        if (count <= 0 || messages.isEmpty()) {
            return List.of();
        }
        int start = Math.max(0, messages.size() - count);
        return List.copyOf(messages.subList(start, messages.size()));
    }

    public synchronized List<VectorStore.EmbeddingEntry> searchRelevantMemories(String query, int k) {
        return vectorStore.similaritySearch(query, k);
    }

    public synchronized String formatMessages() {
        StringBuilder formatted = new StringBuilder();
        for (ChatMessage message : messages) {
            formatted.append(message.role)
                    .append(": ")
                    .append(message.content)
                    .append("\n");
        }
        return formatted.toString();
    }

    public synchronized void clear() {
        messages.clear();
        vectorStore.clear();
        trimmedMessageCount = 0;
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
