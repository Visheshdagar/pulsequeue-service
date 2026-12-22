package com.visheshdagar.pulsequeue.controller;

import com.visheshdagar.pulsequeue.dto.CreateJobRequest;
import com.visheshdagar.pulsequeue.dto.JobResponse;
import com.visheshdagar.pulsequeue.dto.QueueStatsResponse;
import com.visheshdagar.pulsequeue.model.JobStatus;
import com.visheshdagar.pulsequeue.model.RateLimitResult;
import com.visheshdagar.pulsequeue.service.JobQueueService;
import com.visheshdagar.pulsequeue.service.TokenBucketRateLimiter;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/v1")
public class JobController {

    private final JobQueueService queueService;
    private final TokenBucketRateLimiter rateLimiter;

    public JobController(JobQueueService queueService, TokenBucketRateLimiter rateLimiter) {
        this.queueService = queueService;
        this.rateLimiter = rateLimiter;
    }

    @GetMapping("/health")
    public Map<String, Object> health() {
        return Map.of("status", "ok", "service", "pulsequeue-service");
    }

    @PostMapping("/jobs")
    public ResponseEntity<?> enqueueJob(
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @RequestHeader(value = "X-Client-Id", defaultValue = "anonymous") String clientId,
            @Valid @RequestBody CreateJobRequest request
    ) {
        RateLimitResult limit = rateLimiter.tryConsume(clientId);
        if (!limit.allowed()) {
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                    .header("Retry-After", String.valueOf(limit.retryAfterSeconds()))
                    .header("X-RateLimit-Remaining", "0")
                    .body(Map.of(
                            "code", "RATE_LIMIT_EXCEEDED",
                            "message", "Token bucket exhausted for client " + clientId,
                            "retryAfterSeconds", limit.retryAfterSeconds()
                    ));
        }

        JobResponse created = queueService.enqueue(clientId, idempotencyKey.trim(), request);
        HttpStatus status = created.duplicate() ? HttpStatus.OK : HttpStatus.CREATED;
        return ResponseEntity.status(status)
                .header("X-RateLimit-Remaining", String.valueOf(limit.remainingTokens()))
                .header("X-Idempotent-Replay", String.valueOf(created.duplicate()))
                .body(created);
    }

    @GetMapping("/jobs")
    public List<JobResponse> listJobs(@RequestParam(required = false) JobStatus status) {
        return queueService.list(status);
    }

    @GetMapping("/jobs/{id}")
    public JobResponse getJob(@PathVariable Long id) {
        return queueService.getById(id);
    }

    @PostMapping("/jobs/{id}/start")
    public JobResponse startJob(@PathVariable Long id) {
        return queueService.markProcessing(id);
    }

    @PostMapping("/jobs/{id}/complete")
    public JobResponse completeJob(@PathVariable Long id) {
        return queueService.markCompleted(id);
    }

    @PostMapping("/jobs/{id}/fail")
    public JobResponse failJob(
            @PathVariable Long id,
            @RequestBody(required = false) Map<String, String> body
    ) {
        String error = body != null ? body.get("error") : "Worker delivery failed";
        return queueService.recordFailure(id, error);
    }

    @PostMapping("/jobs/{id}/replay")
    public JobResponse replayJob(@PathVariable Long id) {
        return queueService.replayFromDlq(id);
    }

    @GetMapping("/stats")
    public QueueStatsResponse stats() {
        return queueService.stats();
    }
}
