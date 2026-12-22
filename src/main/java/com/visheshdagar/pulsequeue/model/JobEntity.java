package com.visheshdagar.pulsequeue.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(
        name = "jobs",
        indexes = {
                @Index(name = "idx_jobs_status", columnList = "status"),
                @Index(name = "idx_jobs_idempotency", columnList = "idempotencyKey", unique = true)
        }
)
public class JobEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 120)
    private String jobType;

    @Column(nullable = false, length = 120)
    private String clientId;

    @Column(nullable = false, unique = true, length = 128)
    private String idempotencyKey;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String payload;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private JobStatus status = JobStatus.PENDING;

    @Column(nullable = false)
    private int attempts = 0;

    @Column(nullable = false)
    private int maxRetries = 3;

    @Column(length = 500)
    private String lastError;

    @Column(nullable = false)
    private Instant nextAttemptAt = Instant.now();

    @Column(nullable = false)
    private Instant createdAt = Instant.now();

    @Column(nullable = false)
    private Instant updatedAt = Instant.now();

    public JobEntity() {
    }

    public JobEntity(String jobType, String clientId, String idempotencyKey, String payload, int maxRetries) {
        this.jobType = jobType;
        this.clientId = clientId;
        this.idempotencyKey = idempotencyKey;
        this.payload = payload;
        this.maxRetries = maxRetries;
        this.status = JobStatus.PENDING;
        this.attempts = 0;
        Instant now = Instant.now();
        this.nextAttemptAt = now;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public Long getId() { return id; }
    public String getJobType() { return jobType; }
    public String getClientId() { return clientId; }
    public String getIdempotencyKey() { return idempotencyKey; }
    public String getPayload() { return payload; }
    public JobStatus getStatus() { return status; }
    public int getAttempts() { return attempts; }
    public int getMaxRetries() { return maxRetries; }
    public String getLastError() { return lastError; }
    public Instant getNextAttemptAt() { return nextAttemptAt; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }

    public void setStatus(JobStatus status) {
        this.status = status;
        this.updatedAt = Instant.now();
    }

    public void incrementAttempts() {
        this.attempts += 1;
        this.updatedAt = Instant.now();
    }

    public void resetForReplay() {
        this.attempts = 0;
        this.lastError = null;
        this.status = JobStatus.PENDING;
        Instant now = Instant.now();
        this.nextAttemptAt = now;
        this.updatedAt = now;
    }

    public void setLastError(String lastError) {
        this.lastError = lastError;
        this.updatedAt = Instant.now();
    }

    public void setNextAttemptAt(Instant nextAttemptAt) {
        this.nextAttemptAt = nextAttemptAt;
        this.updatedAt = Instant.now();
    }
}
