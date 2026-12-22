package com.visheshdagar.pulsequeue.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateJobRequest(
        @NotBlank(message = "jobType is required")
        @Size(max = 120)
        String jobType,

        @NotBlank(message = "payload is required")
        String payload,

        @Min(value = 1, message = "maxRetries must be >= 1")
        @Max(value = 10, message = "maxRetries must be <= 10")
        Integer maxRetries
) {
    public int resolvedMaxRetries() {
        return maxRetries == null ? 3 : maxRetries;
    }
}
