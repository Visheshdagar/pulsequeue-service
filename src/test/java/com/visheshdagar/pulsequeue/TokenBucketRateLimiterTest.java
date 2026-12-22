package com.visheshdagar.pulsequeue;

import com.visheshdagar.pulsequeue.model.RateLimitResult;
import com.visheshdagar.pulsequeue.service.TokenBucketRateLimiter;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TokenBucketRateLimiterTest {

    @Test
    void enforcesCapacityAndRefillsOverTime() {
        AtomicLong clock = new AtomicLong(1_000_000L);
        TokenBucketRateLimiter limiter = new TokenBucketRateLimiter(2, 60, clock::get); // 1 token/sec

        RateLimitResult first = limiter.tryConsume("client-a");
        RateLimitResult second = limiter.tryConsume("client-a");
        RateLimitResult third = limiter.tryConsume("client-a");

        assertTrue(first.allowed());
        assertEquals(1, first.remainingTokens());
        assertTrue(second.allowed());
        assertEquals(0, second.remainingTokens());
        assertFalse(third.allowed());
        assertTrue(third.retryAfterSeconds() >= 1);

        // Advance 1 second -> 1 token refilled
        clock.addAndGet(1_000L);
        RateLimitResult afterRefill = limiter.tryConsume("client-a");
        assertTrue(afterRefill.allowed());
    }

    @Test
    void isolatesBucketsPerClient() {
        TokenBucketRateLimiter limiter = new TokenBucketRateLimiter(1, 1, System::currentTimeMillis);
        assertTrue(limiter.tryConsume("alice").allowed());
        assertFalse(limiter.tryConsume("alice").allowed());
        assertTrue(limiter.tryConsume("bob").allowed());
    }
}
