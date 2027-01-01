package com.steve.ai.ai;

/**
 * Bounded exponential backoff for transient provider failures.
 *
 * <p>The policy is deliberately small and deterministic so provider clients
 * share identical retry decisions and tests do not need to sleep.</p>
 */
public final class RetryPolicy {
    public static final int DEFAULT_MAX_ATTEMPTS = 3;
    public static final long DEFAULT_BASE_DELAY_MS = 1_000L;
    public static final long DEFAULT_MAX_DELAY_MS = 30_000L;

    private final int maxAttempts;
    private final long baseDelayMs;
    private final long maxDelayMs;

    public RetryPolicy(int maxAttempts, long baseDelayMs, long maxDelayMs) {
        if (maxAttempts < 1) {
            throw new IllegalArgumentException("maxAttempts must be at least 1");
        }
        if (baseDelayMs < 0 || maxDelayMs < baseDelayMs) {
            throw new IllegalArgumentException("delays must be non-negative and maxDelayMs >= baseDelayMs");
        }
        this.maxAttempts = maxAttempts;
        this.baseDelayMs = baseDelayMs;
        this.maxDelayMs = maxDelayMs;
    }

    public static RetryPolicy defaults() {
        return new RetryPolicy(DEFAULT_MAX_ATTEMPTS, DEFAULT_BASE_DELAY_MS, DEFAULT_MAX_DELAY_MS);
    }

    public int maxAttempts() {
        return maxAttempts;
    }

    public long baseDelayMs() {
        return baseDelayMs;
    }

    public long maxDelayMs() {
        return maxDelayMs;
    }

    /**
     * @param attemptsMade number of requests already attempted (1 after the first failure)
     * @return whether another attempt may be made
     */
    public boolean hasAttemptsLeft(int attemptsMade) {
        return attemptsMade < maxAttempts;
    }

    /**
     * Rate limits, request timeouts and server-side failures are safe to retry.
     * Authentication, permission and bad-request failures are not.
     */
    public boolean isRetryableStatus(int statusCode) {
        return statusCode == 408 || statusCode == 429 || (statusCode >= 500 && statusCode <= 599);
    }

    /**
     * Delay before retry number {@code attempt} (zero-based: 0 is the first retry).
     */
    public long delayMillis(int attempt) {
        if (attempt < 0) {
            throw new IllegalArgumentException("attempt must not be negative");
        }
        if (baseDelayMs == 0) {
            return 0;
        }
        long delay = baseDelayMs;
        for (int i = 0; i < attempt && delay < maxDelayMs; i++) {
            if (delay > maxDelayMs / 2) {
                return maxDelayMs;
            }
            delay *= 2;
        }
        return Math.min(delay, maxDelayMs);
    }

    /**
     * Uses a numeric {@code Retry-After} header (seconds) when present and valid,
     * capped at the policy maximum; otherwise falls back to exponential backoff.
     */
    public long delayMillis(int attempt, String retryAfterHeader) {
        long exponential = delayMillis(attempt);
        long fromHeader = parseRetryAfterMillis(retryAfterHeader);
        if (fromHeader < 0) {
            return exponential;
        }
        return Math.min(fromHeader, maxDelayMs);
    }

    private static boolean isAllDigits(String value) {
        if (value.isEmpty()) {
            return false;
        }
        for (int i = 0; i < value.length(); i++) {
            if (!Character.isDigit(value.charAt(i))) {
                return false;
            }
        }
        return true;
    }

    /**
     * @return delay in milliseconds, or -1 when the header is absent or not a number
     */
    static long parseRetryAfterMillis(String header) {
        if (header == null) {
            return -1;
        }
        String trimmed = header.strip();
        if (trimmed.isEmpty()) {
            return -1;
        }
        try {
            long seconds = Long.parseLong(trimmed);
            if (seconds < 0) {
                return -1;
            }
            // Guard against overflow for absurd header values; the caller caps anyway.
            if (seconds > Long.MAX_VALUE / 1000L) {
                return Long.MAX_VALUE;
            }
            return seconds * 1000L;
        } catch (NumberFormatException ignored) {
            // A huge all-digit value means "wait a very long time" and is capped by the caller.
            if (isAllDigits(trimmed)) {
                return Long.MAX_VALUE;
            }
            return -1;
        }
    }
}
