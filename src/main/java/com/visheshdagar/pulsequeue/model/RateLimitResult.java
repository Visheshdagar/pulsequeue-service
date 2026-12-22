package com.visheshdagar.pulsequeue.model;

public record RateLimitResult(boolean allowed, int remainingTokens, long retryAfterSeconds) {
}
