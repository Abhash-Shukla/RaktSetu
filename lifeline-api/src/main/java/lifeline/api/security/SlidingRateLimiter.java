package lifeline.api.security;

import java.util.concurrent.atomic.AtomicInteger;

/**
 * Simple thread-safe fixed/sliding 60-second window rate limiter per key (e.g. client IP).
 */
public final class SlidingRateLimiter {

    private final int limit;
    private final AtomicInteger counter = new AtomicInteger(0);
    private volatile long windowStart = System.currentTimeMillis();

    public SlidingRateLimiter(int limit) {
        if (limit <= 0) {
            throw new IllegalArgumentException("limit must be positive, got: " + limit);
        }
        this.limit = limit;
    }

    public synchronized boolean tryAcquire() {
        long now = System.currentTimeMillis();
        if (now - windowStart > 60_000L) {
            counter.set(0);
            windowStart = now;
        }
        return counter.incrementAndGet() <= limit;
    }
}
