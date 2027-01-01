package com.steve.ai.agent;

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

class ConversationalMemoryTest {

    @Test
    void rejectsNonPositiveTokenBudget() {
        assertThrows(IllegalArgumentException.class, () -> new ConversationalMemory(0));
        assertThrows(IllegalArgumentException.class, () -> new ConversationalMemory(-10));
        assertEquals(64, new ConversationalMemory(64).getMaxTokens());
    }

    @Test
    void rejectsNullMessages() {
        ConversationalMemory memory = new ConversationalMemory(256);
        assertThrows(IllegalArgumentException.class, () -> memory.addUserMessage(null));
        assertThrows(IllegalArgumentException.class, () -> memory.addAssistantMessage(null));
    }

    @Test
    void recordsUserAndAssistantMessagesInOrder() {
        ConversationalMemory memory = new ConversationalMemory(256);
        memory.addUserMessage("mine iron");
        memory.addAssistantMessage("on it");
        List<ConversationalMemory.ChatMessage> recent = memory.getRecentMessages(10);
        assertEquals(2, recent.size());
        assertEquals("user", recent.get(0).role);
        assertEquals("mine iron", recent.get(0).content);
        assertEquals("assistant", recent.get(1).role);
        assertEquals("on it", recent.get(1).content);
        assertTrue(recent.get(0).timestamp <= recent.get(1).timestamp);
    }

    @Test
    void recentMessagesAreLimitedToNewestEntries() {
        ConversationalMemory memory = new ConversationalMemory(1024);
        memory.addUserMessage("first");
        memory.addUserMessage("second");
        memory.addUserMessage("third");
        List<ConversationalMemory.ChatMessage> recent = memory.getRecentMessages(2);
        assertEquals(List.of("second", "third"), recent.stream().map(m -> m.content).toList());
    }

    @Test
    void nonPositiveRecentCountReturnsEmpty() {
        ConversationalMemory memory = new ConversationalMemory(256);
        memory.addUserMessage("first");
        assertTrue(memory.getRecentMessages(0).isEmpty());
        assertTrue(memory.getRecentMessages(-3).isEmpty());
    }

    @Test
    void countLargerThanHistoryReturnsAllMessages() {
        ConversationalMemory memory = new ConversationalMemory(256);
        memory.addUserMessage("only");
        assertEquals(1, memory.getRecentMessages(100).size());
    }

    @Test
    void recentMessagesAreImmutableSnapshots() {
        ConversationalMemory memory = new ConversationalMemory(256);
        memory.addUserMessage("first");
        List<ConversationalMemory.ChatMessage> snapshot = memory.getRecentMessages(5);
        memory.addUserMessage("second");
        assertEquals(1, snapshot.size());
        assertThrows(UnsupportedOperationException.class, () -> snapshot.add(null));
    }

    @Test
    void formatMessagesUsesRolePrefixPerLine() {
        ConversationalMemory memory = new ConversationalMemory(256);
        assertEquals("", memory.formatMessages());
        memory.addUserMessage("mine iron");
        memory.addAssistantMessage("ok");
        assertEquals("user: mine iron\nassistant: ok\n", memory.formatMessages());
    }

    @Test
    void clearRemovesConversationMessages() {
        ConversationalMemory memory = new ConversationalMemory(256);
        memory.addUserMessage("mine iron");
        memory.clear();
        assertTrue(memory.getRecentMessages(10).isEmpty());
        assertEquals("", memory.formatMessages());
    }

    @Test
    void searchReturnsOnlyRelatedMessages() {
        ConversationalMemory memory = new ConversationalMemory(1024);
        memory.addUserMessage("mine iron ore in the cave");
        memory.addAssistantMessage("I will build a wooden house");
        List<VectorStore.EmbeddingEntry> results = memory.searchRelevantMemories("mine iron ore", 5);
        assertEquals(1, results.size());
        assertEquals("user", results.get(0).metadata.get("role"));
        assertEquals("mine iron ore in the cave", results.get(0).text);
        assertTrue(memory.searchRelevantMemories("   ", 5).isEmpty());
        assertTrue(memory.searchRelevantMemories("iron", 0).isEmpty());
    }

    @Test
    void tokenEstimateIsCodePointBasedAndBounded() {
        assertEquals(0, ConversationalMemory.estimateTokens(null));
        assertEquals(0, ConversationalMemory.estimateTokens(""));
        assertEquals(1, ConversationalMemory.estimateTokens("a"));
        assertEquals(1, ConversationalMemory.estimateTokens("abcd"));
        assertEquals(2, ConversationalMemory.estimateTokens("abcde"));
        assertEquals(1, ConversationalMemory.estimateTokens("\uD83D\uDE00\uD83D\uDE00\uD83D\uDE00\uD83D\uDE00"));
        assertEquals(2, ConversationalMemory.estimateTokens("ééééé"));
    }

    @Test
    void oldMessagesAreTrimmedWhenBudgetIsExceeded() {
        // Each 8-char message costs 4 overhead + 2 tokens = 6 tokens.
        ConversationalMemory memory = new ConversationalMemory(20);
        assertEquals(0, memory.getEstimatedTokenCount());

        memory.addUserMessage("msg00001");
        memory.addAssistantMessage("msg00002");
        memory.addUserMessage("msg00003");
        assertEquals(3, memory.getMessageCount());
        assertEquals(18, memory.getEstimatedTokenCount());
        assertEquals(0, memory.getTrimmedMessageCount());

        memory.addAssistantMessage("msg00004");
        assertEquals(3, memory.getMessageCount());
        assertEquals(18, memory.getEstimatedTokenCount());
        assertEquals(1, memory.getTrimmedMessageCount());
        assertEquals(List.of("msg00002", "msg00003", "msg00004"),
            memory.getRecentMessages(10).stream().map(m -> m.content).toList());
        assertTrue(memory.getEstimatedTokenCount() <= memory.getMaxTokens());

        memory.addUserMessage("msg00005");
        assertEquals(2, memory.getTrimmedMessageCount());
        assertEquals(List.of("msg00003", "msg00004", "msg00005"),
            memory.getRecentMessages(10).stream().map(m -> m.content).toList());
    }

    @Test
    void newestOversizedMessageIsKeptEvenOverBudget() {
        ConversationalMemory memory = new ConversationalMemory(5);
        String longMessage = "x".repeat(100);
        memory.addUserMessage("tiny");
        memory.addUserMessage(longMessage);
        assertEquals(1, memory.getMessageCount());
        assertEquals(longMessage, memory.getRecentMessages(10).get(0).content);
        assertEquals(1, memory.getTrimmedMessageCount());
        assertTrue(memory.getEstimatedTokenCount() > memory.getMaxTokens());
    }

    @Test
    void formattingOnlyIncludesRetainedMessages() {
        ConversationalMemory memory = new ConversationalMemory(6);
        memory.addUserMessage("firstmsg");
        memory.addUserMessage("secondmg");
        assertEquals("user: secondmg\n", memory.formatMessages());
    }

    @Test
    void trimmedMessagesRemainSearchableInTheVectorIndex() {
        ConversationalMemory memory = new ConversationalMemory(20);
        memory.addUserMessage("mine iron ore in the deep cave");
        memory.addAssistantMessage("ok123456");
        memory.addUserMessage("followme");
        assertTrue(memory.getMessageCount() <= 2);
        assertTrue(memory.getTrimmedMessageCount() >= 1);
        List<VectorStore.EmbeddingEntry> results = memory.searchRelevantMemories("mine iron ore", 5);
        assertTrue(results.stream().anyMatch(e -> e.text.equals("mine iron ore in the deep cave")));
    }

    @Test
    void clearResetsTrimCounters() {
        ConversationalMemory memory = new ConversationalMemory(6);
        memory.addUserMessage("firstmsg");
        memory.addUserMessage("secondmg");
        assertEquals(1, memory.getTrimmedMessageCount());
        memory.clear();
        assertEquals(0, memory.getMessageCount());
        assertEquals(0, memory.getTrimmedMessageCount());
        assertEquals(0, memory.getEstimatedTokenCount());
    }

    @Test
    void clearAlsoRemovesVectorMemories() {
        ConversationalMemory memory = new ConversationalMemory(1024);
        memory.addUserMessage("mine iron ore in the cave");
        assertEquals(1, memory.searchRelevantMemories("mine iron ore", 5).size());
        memory.clear();
        assertTrue(memory.searchRelevantMemories("mine iron ore", 5).isEmpty());
        memory.addUserMessage("mine iron ore in the cave");
        assertEquals(1, memory.searchRelevantMemories("mine iron ore", 5).size());
    }

    @Test
    void concurrentAddsAndReadsAreSafe() throws Exception {
        ConversationalMemory memory = new ConversationalMemory(1_000_000);
        int threads = 4;
        int perThread = 40;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<?>> futures = new ArrayList<>();
        try {
            for (int thread = 0; thread < threads; thread++) {
                final int worker = thread;
                futures.add(pool.submit(() -> {
                    start.await();
                    for (int i = 0; i < perThread; i++) {
                        memory.addUserMessage("worker " + worker + " mine iron ore " + i);
                        memory.getRecentMessages(5);
                        memory.formatMessages();
                        memory.searchRelevantMemories("mine iron ore", 3);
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
        assertEquals(threads * perThread, memory.getMessageCount());
        assertEquals(0, memory.getTrimmedMessageCount());
    }
}
