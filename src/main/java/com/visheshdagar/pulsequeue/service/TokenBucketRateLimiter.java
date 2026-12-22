package com.visheshdagar.pulsequeue.service;

import com.visheshdagar.pulsequeue.model.RateLimitResult;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.concurrent.ConcurrentHashMap;
import java.util.function.LongSupplier;

/**
 * Thread-safe per-client token bucket rate limiter.
 */
@Service
public class TokenBucketRateLimiter {

    private final int capacity;
    private final double refillPerSecond;
    private final LongSupplier clockMillis;
    private final ConcurrentHashMap<String, Bucket> buckets = new ConcurrentHashMap<>();

    @Autowired
    public TokenBucketRateLimiter(
            @Value("${pulsequeue.rate-limit.capacity:10}") int capacity,
            @Value("${pulsequeue.rate-limit.refill-per-minute:30}") int refillPerMinute
    ) {
        this(capacity, refillPerMinute, System::currentTimeMillis);
    }

    public TokenBucketRateLimiter(int capacity, int refillPerMinute, LongSupplier clockMillis) {
        this.capacity = capacity;
        this.refillPerSecond = Math.max(0.01, refillPerMinute / 60.0);
        this.clockMillis = clockMillis;
    }

    public RateLimitResult tryConsume(String clientId) {
        long now = clockMillis.getAsLong();
        Bucket bucket = buckets.computeIfAbsent(clientId, key -> new Bucket(capacity, now));
        synchronized (bucket) {
            double elapsedSeconds = Math.max(0.0, (now - bucket.lastRefillMillis) / 1000.0);
            double refilled = bucket.tokens + (elapsedSeconds * refillPerSecond);
            bucket.tokens = Math.min(capacity, refilled);
            bucket.lastRefillMillis = now;

            if (bucket.tokens >= 1.0) {
                bucket.tokens -= 1.0;
                return new RateLimitResult(true, (int) Math.floor(bucket.tokens), 0L);
            }

            double needed = 1.0 - bucket.tokens;
            long retryAfter = Math.max(1L, (long) Math.ceil(needed / refillPerSecond));
            return new RateLimitResult(false, 0, retryAfter);
        }
    }

    private static final class Bucket {
        double tokens;
        long lastRefillMillis;

        Bucket(double tokens, long lastRefillMillis) {
            this.tokens = tokens;
            this.lastRefillMillis = lastRefillMillis;
        }
    }
}
