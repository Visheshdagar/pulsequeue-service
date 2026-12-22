package com.visheshdagar.pulsequeue.repository;

import com.visheshdagar.pulsequeue.model.JobEntity;
import com.visheshdagar.pulsequeue.model.JobStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface JobRepository extends JpaRepository<JobEntity, Long> {
    Optional<JobEntity> findByIdempotencyKey(String idempotencyKey);
    List<JobEntity> findByStatusOrderByCreatedAtDesc(JobStatus status);
    List<JobEntity> findAllByOrderByCreatedAtDesc();
    long countByStatus(JobStatus status);
}
