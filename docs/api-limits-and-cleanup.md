# Request limits and conversation retention

Spring Boot reads these settings with the following defaults.

```dotenv
AI_RATE_LIMIT_ENABLED=true
AI_REQUESTS_PER_MINUTE=30
AI_GLOBAL_REQUESTS_PER_MINUTE=120
MEMORY_CLEANUP_ENABLED=false
MEMORY_CLEANUP_BATCH_SIZE=100
```

The [owner Compose file](../compose.resume.yaml) reads both numeric request limits from the root `.env`. It leaves rate limiting enabled and explicitly disables scheduled cleanup. Setting `MEMORY_CLEANUP_ENABLED` in `.env` alone cannot override that choice. Review the deletion policy below before changing the service environment. Recreate the API after changing Compose settings. For a directly launched backend, restart Spring Boot.

## Local request budget

The filter counts POST requests, including session creation, profile updates and invalid requests. The default budgets allow 30 per remote address and 120 across the instance each minute. When either budget is exhausted, the server returns HTTP 429 with a `Retry-After` delay in seconds. GET, DELETE and OPTIONS remain available. Counters reset at the next minute boundary or on restart. The filter tracks at most 10,000 distinct addresses per window.

This is intended for a single process. Two active instances, including local ports 8080 and 8081, have separate budgets. A fixed window can admit bursts across the boundary. AI calls, embeddings and retries inside a request are not counted individually. Set independent provider spending limits before public use. Behind a proxy, verify the actual remote address seen by the application. Never trust an arbitrary client-supplied forwarding header. For multiple replicas use a shared gateway or distributed rate limiter.

## Retention

Memory access checks expiry even while cleanup is disabled. If enabled, the scheduled job permanently deletes up to one batch of expired conversations each run. Their messages are removed by the V2 foreign key. Documents and embeddings are outside the query. The first run is one minute after startup and subsequent runs are 15 minutes apart after completion. Batch size must be 1 to 1000. Expiration uses the existing expires_at value, with no automatic extension for new messages.

Preview counts in the target PostgreSQL database before enabling deletion:

```sql
SELECT count(*) AS expired FROM conversations WHERE expires_at <= CURRENT_TIMESTAMP;
```

Leave cleanup disabled until the retention policy is appropriate for the data. Turning the flag off stops future runs after restart and cannot recover deleted rows.

## Verification

Run from `backend` with a disposable PostgreSQL database configured as described in [Contributing](../CONTRIBUTING.md#run-relevant-checks).

```powershell
.\mvnw.cmd "-Dtest=ApiRateLimitFilterTest,ExpiredConversationCleanupIntegrationTest" "-DliveCleanup=true" test
```

The integration test disables scheduled deletion, ingestion and migration. It uses temporary tables inside a rollback-only test transaction. No live Gemini calls are needed.
