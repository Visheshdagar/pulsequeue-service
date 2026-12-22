package com.visheshdagar.pulsequeue.dto;

import com.visheshdagar.pulsequeue.model.JobEntity;
import com.visheshdagar.pulsequeue.model.JobStatus;

import java.time.Instant;

public record JobResponse(
        Long id,
        String jobType,
        String clientId,
        String idempotencyKey,
        String payload,
        JobStatus status,
        int attempts,
        int maxRetries,
        String lastError,
        Instant nextAttemptAt,
        Instant createdAt,
        Instant updatedAt,
        boolean duplicate
) {
    public static JobResponse from(JobEntity e, boolean duplicate) {
        return new JobResponse(
                e.getId(),
                e.getJobType(),
                e.getClientId(),
                e.getIdempotencyKey(),
                e.getPayload(),
                e.getStatus(),
                e.getAttempts(),
                e.getMaxRetries(),
                e.getLastError(),
                e.getNextAttemptAt(),
                e.getCreatedAt(),
                e.getUpdatedAt(),
                duplicate
        );
    }
}
