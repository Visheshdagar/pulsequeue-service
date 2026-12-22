package com.visheshdagar.pulsequeue.dto;

public record QueueStatsResponse(
        long total,
        long pending,
        long processing,
        long completed,
        long failed,
        long deadLetter
) {
}
