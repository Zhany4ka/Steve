package com.steve.ai.ai;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RetryPolicyTest {

    @Test
    void defaultsUseThreeAttemptsOneSecondBaseAndThirtySecondCap() {
        RetryPolicy policy = RetryPolicy.defaults();
        assertEquals(3, policy.maxAttempts());
        assertEquals(1_000L, policy.baseDelayMs());
        assertEquals(30_000L, policy.maxDelayMs());
    }

    @Test
    void rejectsInvalidConfiguration() {
        assertThrows(IllegalArgumentException.class, () -> new RetryPolicy(0, 100, 1000));
        assertThrows(IllegalArgumentException.class, () -> new RetryPolicy(3, -1, 1000));
        assertThrows(IllegalArgumentException.class, () -> new RetryPolicy(3, 2000, 1000));
        assertThrows(IllegalArgumentException.class, () -> new RetryPolicy(3, 100, 100).delayMillis(-1));
    }

    @Test
    void tracksRemainingAttempts() {
        RetryPolicy policy = new RetryPolicy(3, 10, 100);
        assertTrue(policy.hasAttemptsLeft(0));
        assertTrue(policy.hasAttemptsLeft(2));
        assertFalse(policy.hasAttemptsLeft(3));
        assertFalse(policy.hasAttemptsLeft(4));
    }

    @Test
    void classifiesRetryableStatuses() {
        RetryPolicy policy = RetryPolicy.defaults();
        assertTrue(policy.isRetryableStatus(408));
        assertTrue(policy.isRetryableStatus(429));
        assertTrue(policy.isRetryableStatus(500));
        assertTrue(policy.isRetryableStatus(502));
        assertTrue(policy.isRetryableStatus(503));
        assertTrue(policy.isRetryableStatus(599));

        assertFalse(policy.isRetryableStatus(200));
        assertFalse(policy.isRetryableStatus(400));
        assertFalse(policy.isRetryableStatus(401));
        assertFalse(policy.isRetryableStatus(403));
        assertFalse(policy.isRetryableStatus(404));
        assertFalse(policy.isRetryableStatus(600));
    }

    @Test
    void doublesDelayAndCapsAtMaximum() {
        RetryPolicy policy = new RetryPolicy(10, 1_000, 8_000);
        assertEquals(1_000, policy.delayMillis(0));
        assertEquals(2_000, policy.delayMillis(1));
        assertEquals(4_000, policy.delayMillis(2));
        assertEquals(8_000, policy.delayMillis(3));
        assertEquals(8_000, policy.delayMillis(4));
        assertEquals(8_000, policy.delayMillis(1000));
    }

    @Test
    void zeroBaseDelayMeansImmediateRetry() {
        RetryPolicy policy = new RetryPolicy(2, 0, 0);
        assertEquals(0, policy.delayMillis(0));
        assertEquals(0, policy.delayMillis(5));
    }

    @Test
    void honoursRetryAfterHeaderInSeconds() {
        RetryPolicy policy = new RetryPolicy(3, 1_000, 30_000);
        assertEquals(5_000, policy.delayMillis(0, "5"));
        assertEquals(5_000, policy.delayMillis(0, " 5 "));
        assertEquals(0, policy.delayMillis(0, "0"));
    }

    @Test
    void capsRetryAfterAtPolicyMaximum() {
        RetryPolicy policy = new RetryPolicy(3, 1_000, 30_000);
        assertEquals(30_000, policy.delayMillis(0, "120"));
        assertEquals(30_000, policy.delayMillis(0, "999999999999999999999"));
    }

    @Test
    void invalidRetryAfterFallsBackToExponentialDelay() {
        RetryPolicy policy = new RetryPolicy(3, 1_000, 30_000);
        assertEquals(2_000, policy.delayMillis(1, null));
        assertEquals(2_000, policy.delayMillis(1, ""));
        assertEquals(2_000, policy.delayMillis(1, "soon"));
        assertEquals(2_000, policy.delayMillis(1, "-5"));
        assertEquals(2_000, policy.delayMillis(1, "1.5"));
    }
}
