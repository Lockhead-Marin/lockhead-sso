package org.keycloak.lockhead.passwordpolicy;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.function.LongSupplier;

/**
 * Thread-safe sliding-window rate limiter for the live password rule check endpoint.
 */
public class PasswordCheckRateLimiter {

    public static final int DEFAULT_MAX_REQUESTS = 30;
    public static final long DEFAULT_WINDOW_MILLIS = 60_000L;
    private static final int MAX_TRACKED_KEYS = 10_000;

    private final int maxRequests;
    private final long windowMillis;
    private final LongSupplier clock;
    private final ConcurrentMap<String, Deque<Long>> buckets = new ConcurrentHashMap<>();

    public PasswordCheckRateLimiter() {
        this(DEFAULT_MAX_REQUESTS, DEFAULT_WINDOW_MILLIS, System::currentTimeMillis);
    }

    public PasswordCheckRateLimiter(int maxRequests, long windowMillis, LongSupplier clock) {
        if (maxRequests <= 0) {
            throw new IllegalArgumentException("maxRequests must be positive");
        }
        if (windowMillis <= 0) {
            throw new IllegalArgumentException("windowMillis must be positive");
        }
        this.maxRequests = maxRequests;
        this.windowMillis = windowMillis;
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    /**
     * Attempts to record one request for {@code key} within the sliding window.
     *
     * @param key rate-limit key (session ID and/or IP address)
     * @return {@code true} if allowed, {@code false} if rate-limited
     */
    public boolean tryAcquire(String key) {
        Objects.requireNonNull(key, "key");
        long now = clock.getAsLong();
        long cutoff = now - windowMillis;

        if (buckets.size() > MAX_TRACKED_KEYS) {
            evictExpired(cutoff);
        }

        Deque<Long> timestamps = buckets.computeIfAbsent(key, k -> new ArrayDeque<>());
        synchronized (timestamps) {
            while (!timestamps.isEmpty() && timestamps.peekFirst() <= cutoff) {
                timestamps.pollFirst();
            }
            if (timestamps.size() >= maxRequests) {
                return false;
            }
            timestamps.addLast(now);
            return true;
        }
    }

    private void evictExpired(long cutoff) {
        buckets.forEach((key, timestamps) -> {
            synchronized (timestamps) {
                while (!timestamps.isEmpty() && timestamps.peekFirst() <= cutoff) {
                    timestamps.pollFirst();
                }
                if (timestamps.isEmpty()) {
                    buckets.remove(key, timestamps);
                }
            }
        });
    }
}
