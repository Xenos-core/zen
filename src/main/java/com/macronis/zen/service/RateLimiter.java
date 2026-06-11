package com.macronis.zen.service;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

public class RateLimiter {

    private final int messagesPerMinute;
    private final int burst;
    private final ConcurrentHashMap<String, TokenBucket> buckets = new ConcurrentHashMap<>();
    private final long refillIntervalNanos;

    public RateLimiter(int messagesPerMinute, int burst) {
        this.messagesPerMinute = messagesPerMinute;
        this.burst = burst;
        this.refillIntervalNanos = 60_000_000_000L / messagesPerMinute;
    }

    public boolean tryAcquire(String key) {
        TokenBucket bucket = buckets.computeIfAbsent(key, k -> new TokenBucket(burst));
        return bucket.tryConsume();
    }

    public void reset(String key) {
        buckets.remove(key);
    }

    public void shutdown() {
        buckets.clear();
    }

    private class TokenBucket {
        private final AtomicInteger tokens;
        private final AtomicLong lastRefill;
        private final int maxTokens;

        TokenBucket(int maxTokens) {
            this.tokens = new AtomicInteger(maxTokens);
            this.lastRefill = new AtomicLong(System.nanoTime());
            this.maxTokens = maxTokens;
        }

        synchronized boolean tryConsume() {
            refill();
            int current = tokens.get();
            if (current > 0) {
                tokens.decrementAndGet();
                return true;
            }
            return false;
        }

        private void refill() {
            long now = System.nanoTime();
            long last = lastRefill.get();
            long elapsed = now - last;
            if (elapsed >= refillIntervalNanos) {
                long tokensToAdd = elapsed / refillIntervalNanos;
                if (tokensToAdd > 0) {
                    long newLast = last + (tokensToAdd * refillIntervalNanos);
                    if (lastRefill.compareAndSet(last, newLast)) {
                        tokens.updateAndGet(current -> Math.min(maxTokens, current + (int) tokensToAdd));
                    }
                }
            }
        }
    }
}