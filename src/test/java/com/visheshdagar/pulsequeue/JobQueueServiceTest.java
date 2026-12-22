package com.visheshdagar.pulsequeue;

import com.visheshdagar.pulsequeue.dto.CreateJobRequest;
import com.visheshdagar.pulsequeue.dto.JobResponse;
import com.visheshdagar.pulsequeue.model.JobStatus;
import com.visheshdagar.pulsequeue.service.JobQueueService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@Transactional
class JobQueueServiceTest {

    @Autowired
    private JobQueueService queueService;

    @Test
    void enqueueIsIdempotentForSameKey() {
        CreateJobRequest req = new CreateJobRequest("email.welcome", "{\"to\":\"a@b.com\"}", 3);
        JobResponse first = queueService.enqueue("svc-1", "idem-001", req);
        JobResponse replay = queueService.enqueue("svc-1", "idem-001", req);

        assertFalse(first.duplicate());
        assertTrue(replay.duplicate());
        assertEquals(first.id(), replay.id());
    }

    @Test
    void transitionsToDeadLetterAndSupportsReplay() {
        JobResponse job = queueService.enqueue(
                "svc-2",
                "idem-dlq-01",
                new CreateJobRequest("webhook.send", "{\"event\":\"invoice.paid\"}", 2)
        );

        queueService.markProcessing(job.id());
        JobResponse failedOnce = queueService.recordFailure(job.id(), "timeout 1");
        assertEquals(JobStatus.FAILED, failedOnce.status());
        assertEquals(1, failedOnce.attempts());

        queueService.markProcessing(job.id());
        JobResponse dlq = queueService.recordFailure(job.id(), "timeout 2");
        assertEquals(JobStatus.DEAD_LETTER, dlq.status());
        assertEquals(2, dlq.attempts());

        JobResponse replayed = queueService.replayFromDlq(job.id());
        assertEquals(JobStatus.PENDING, replayed.status());
        assertEquals(0, replayed.attempts());
    }

    @Test
    void computesCappedExponentialBackoff() {
        assertEquals(5L, queueService.computeBackoffSeconds(1));
        assertEquals(10L, queueService.computeBackoffSeconds(2));
        assertEquals(20L, queueService.computeBackoffSeconds(3));
        assertEquals(300L, queueService.computeBackoffSeconds(10));
    }
}
