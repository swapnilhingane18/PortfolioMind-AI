# Request limits and conversation retention

Optional settings for the root .env file, with defaults shown:

```dotenv
AI_RATE_LIMIT_ENABLED=true
AI_REQUESTS_PER_MINUTE=30
MEMORY_CLEANUP_ENABLED=false
MEMORY_CLEANUP_BATCH_SIZE=100
```

Restart Spring Boot to change these settings.

## Local request budget

Each server instance counts all POST requests per remote address, including session creation and invalid requests. GET, DELETE and OPTIONS remain available. When a minute is full, the server returns HTTP 429 with a Retry-After delay in seconds. Counters reset at the next minute boundary or on restart. Once 10,000 distinct addresses have been counted, new addresses must wait for the next window.

This is intended for a single process. Two active instances, including local ports 8080 and 8081, have separate budgets. A fixed window can admit bursts across the boundary. AI calls, embeddings and retries inside a request are not counted individually. Set independent provider spending limits before public use. Behind a proxy, verify the actual remote address seen by the application. Never trust an arbitrary client-supplied forwarding header. For multiple replicas use a shared gateway or distributed rate limiter.

## Retention

Memory access checks expiry even while cleanup is disabled. If enabled, the scheduled job permanently deletes up to one batch of expired conversations each run. Their messages are removed by the V2 foreign key. Documents and embeddings are outside the query. The first run is one minute after startup and subsequent runs are 15 minutes apart after completion. Batch size must be 1 to 1000. Expiration uses the existing expires_at value, with no automatic extension for new messages.

Preview counts in the target PostgreSQL database before enabling deletion:

```sql
SELECT count(*) AS expired FROM conversations WHERE expires_at <= CURRENT_TIMESTAMP;
```

Leave cleanup disabled until the retention policy is appropriate for the data. Turning the flag off stops future runs after restart and cannot recover deleted rows.

## Verification

Run from backend with PostgreSQL running and your existing configuration:

```powershell
.\mvnw.cmd "-Dtest=ApiRateLimitFilterTest,ExpiredConversationCleanupIntegrationTest" "-DliveCleanup=true" test
```

The integration test disables scheduled deletion, ingestion and migration. It uses temporary tables inside a rollback-only test transaction. No live Gemini calls are needed.
