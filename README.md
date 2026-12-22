# PulseQueue Service

![CI](https://github.com/Visheshdagar/pulsequeue-service/actions/workflows/ci.yml/badge.svg)
![Java](https://img.shields.io/badge/Java-21-ED8B00?logo=openjdk&logoColor=white)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.4.2-6DB33F?logo=springboot&logoColor=white)
![License](https://img.shields.io/badge/License-MIT-blue.svg)

**Idempotent Job Queue & Token-Bucket Rate-Limited REST API** built with **Java 21**, **Spring Boot 3.4**, **Spring Data JPA**, **H2**, **OpenAPI/Swagger**, and **JUnit 5 + MockMvc**.

> **[Try the Interactive Queue & Rate-Limit Simulator →](https://visheshdagar.github.io/pulsequeue-service/)**

## Key Backend Engineering Patterns

- **Idempotent Job Enqueue (`Idempotency-Key`):** Enforced via a unique database index on `idempotency_key`; duplicate retries return `200 OK` with `X-Idempotent-Replay: true` without creating duplicate jobs.
- **Thread-Safe Token-Bucket Rate Limiter:** Per-client buckets stored in `ConcurrentHashMap` with synchronized continuous refill; returns `HTTP 429 Too Many Requests` with `Retry-After` and `X-RateLimit-Remaining` headers.
- **Exponential Backoff Retries:** Computes capped retry delay `min(300s, 5s × 2^(attempt - 1))`.
- **Dead-Letter Queue (DLQ) & Replay:** Jobs exhausting `maxRetries` transition to `DEAD_LETTER` and can be safely reset and replayed via `POST /v1/jobs/{id}/replay`.
- **Structured Error Contract:** Centralized `@RestControllerAdvice` emits consistent JSON `{ code, message, timestamp }` errors for `400`, `404`, and `409`.
- **OpenAPI Docs & Docker:** Ships with Swagger UI at `/swagger-ui.html`, multi-stage Alpine Dockerfile, and GitHub Actions CI running `mvn -B test package`.

## Architecture

```mermaid
flowchart LR
    C["Client Request<br/>(Idempotency-Key + X-Client-Id)"] --> RL["TokenBucketRateLimiter<br/>(429 Retry-After)"]
    RL --> CTL["JobController (/v1/jobs)"]
    CTL --> SVC["JobQueueService<br/>(Idempotency + Backoff)"]
    SVC --> DB["JPA / H2 Repository<br/>(Unique Idempotency Index)"]
    SVC -->|maxRetries exceeded| DLQ["DEAD_LETTER Queue<br/>(POST /replay)"]
```

## REST API Endpoints

| Method | Endpoint | Description |
| --- | --- | --- |
| `GET` | `/v1/health` | Service health check |
| `POST` | `/v1/jobs` | Enqueue job (requires `Idempotency-Key`, rate-limited per `X-Client-Id`) |
| `GET` | `/v1/jobs?status=PENDING` | List jobs, optionally filtered by status |
| `GET` | `/v1/jobs/{id}` | Retrieve job details |
| `POST` | `/v1/jobs/{id}/start` | Claim job & increment attempt count |
| `POST` | `/v1/jobs/{id}/complete` | Mark job as `COMPLETED` |
| `POST` | `/v1/jobs/{id}/fail` | Record failure, schedule backoff retry, or move to `DEAD_LETTER` |
| `POST` | `/v1/jobs/{id}/replay` | Reset `FAILED` / `DEAD_LETTER` job back to `PENDING` |
| `GET` | `/v1/stats` | Queue status distribution counts |

## Quickstart

```bash
git clone https://github.com/Visheshdagar/pulsequeue-service.git
cd pulsequeue-service

# Run JUnit 5 & MockMvc test suite
mvn -B test

# Run locally (Swagger UI at http://localhost:8080/swagger-ui.html)
mvn spring-boot:run
```

### Docker

```bash
docker build -t pulsequeue-service .
docker run -p 8080:8080 pulsequeue-service
```

### Example Request

```bash
curl -i -X POST http://localhost:8080/v1/jobs \
  -H "Content-Type: application/json" \
  -H "Idempotency-Key: inv-2026-001" \
  -H "X-Client-Id: billing-svc" \
  -d '{"jobType":"webhook.invoice_paid","payload":"{\"invoiceId\":42}","maxRetries":3}'
```

## Author

**Vishesh Dagar** · [Portfolio](https://visheshdagar.github.io) · [GitHub](https://github.com/Visheshdagar) · [LinkedIn](https://www.linkedin.com/in/vishesh-dagar-76a21b374)
