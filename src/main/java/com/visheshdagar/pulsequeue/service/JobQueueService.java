package com.visheshdagar.pulsequeue.service;

import com.visheshdagar.pulsequeue.dto.CreateJobRequest;
import com.visheshdagar.pulsequeue.dto.JobResponse;
import com.visheshdagar.pulsequeue.dto.QueueStatsResponse;
import com.visheshdagar.pulsequeue.model.JobEntity;
import com.visheshdagar.pulsequeue.model.JobStatus;
import com.visheshdagar.pulsequeue.repository.JobRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;

@Service
public class JobQueueService {

    private final JobRepository repository;
    private final long baseDelaySeconds;
    private final long maxDelaySeconds;

    public JobQueueService(
            JobRepository repository,
            @Value("${pulsequeue.retry.base-delay-seconds:5}") long baseDelaySeconds,
            @Value("${pulsequeue.retry.max-delay-seconds:300}") long maxDelaySeconds
    ) {
        this.repository = repository;
        this.baseDelaySeconds = baseDelaySeconds;
        this.maxDelaySeconds = maxDelaySeconds;
    }

    @Transactional
    public JobResponse enqueue(String clientId, String idempotencyKey, CreateJobRequest request) {
        Optional<JobEntity> existing = repository.findByIdempotencyKey(idempotencyKey);
        if (existing.isPresent()) {
            return JobResponse.from(existing.get(), true);
        }
        JobEntity job = new JobEntity(
                request.jobType(),
                clientId,
                idempotencyKey,
                request.payload(),
                request.resolvedMaxRetries()
        );
        return JobResponse.from(repository.save(job), false);
    }

    @Transactional(readOnly = true)
    public JobResponse getById(Long id) {
        JobEntity job = findOrThrow(id);
        return JobResponse.from(job, false);
    }

    @Transactional(readOnly = true)
    public List<JobResponse> list(JobStatus status) {
        List<JobEntity> jobs = (status == null)
                ? repository.findAllByOrderByCreatedAtDesc()
                : repository.findByStatusOrderByCreatedAtDesc(status);
        return jobs.stream().map(j -> JobResponse.from(j, false)).toList();
    }

    @Transactional
    public JobResponse markProcessing(Long id) {
        JobEntity job = findOrThrow(id);
        if (job.getStatus() == JobStatus.COMPLETED || job.getStatus() == JobStatus.DEAD_LETTER) {
            throw new IllegalStateException("Cannot process terminal job in status " + job.getStatus());
        }
        job.incrementAttempts();
        job.setStatus(JobStatus.PROCESSING);
        return JobResponse.from(repository.save(job), false);
    }

    @Transactional
    public JobResponse markCompleted(Long id) {
        JobEntity job = findOrThrow(id);
        job.setStatus(JobStatus.COMPLETED);
        job.setLastError(null);
        return JobResponse.from(repository.save(job), false);
    }

    @Transactional
    public JobResponse recordFailure(Long id, String errorMessage) {
        JobEntity job = findOrThrow(id);
        job.setLastError(errorMessage == null ? "Unknown worker error" : errorMessage);
        if (job.getAttempts() == 0) {
            job.incrementAttempts();
        }
        if (job.getAttempts() >= job.getMaxRetries()) {
            job.setStatus(JobStatus.DEAD_LETTER);
        } else {
            long delay = computeBackoffSeconds(job.getAttempts());
            job.setStatus(JobStatus.FAILED);
            job.setNextAttemptAt(Instant.now().plusSeconds(delay));
        }
        return JobResponse.from(repository.save(job), false);
    }

    @Transactional
    public JobResponse replayFromDlq(Long id) {
        JobEntity job = findOrThrow(id);
        if (job.getStatus() != JobStatus.DEAD_LETTER && job.getStatus() != JobStatus.FAILED) {
            throw new IllegalStateException("Only FAILED or DEAD_LETTER jobs can be replayed");
        }
        job.resetForReplay();
        return JobResponse.from(repository.save(job), false);
    }

    @Transactional(readOnly = true)
    public QueueStatsResponse stats() {
        long pending = repository.countByStatus(JobStatus.PENDING);
        long processing = repository.countByStatus(JobStatus.PROCESSING);
        long completed = repository.countByStatus(JobStatus.COMPLETED);
        long failed = repository.countByStatus(JobStatus.FAILED);
        long dlq = repository.countByStatus(JobStatus.DEAD_LETTER);
        return new QueueStatsResponse(pending + processing + completed + failed + dlq, pending, processing, completed, failed, dlq);
    }

    public long computeBackoffSeconds(int attempt) {
        int exponent = Math.max(0, attempt - 1);
        long raw = baseDelaySeconds * (1L << Math.min(exponent, 10));
        return Math.min(maxDelaySeconds, raw);
    }

    private JobEntity findOrThrow(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Job not found: " + id));
    }
}
