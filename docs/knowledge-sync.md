# Sync a portfolio folder at startup

Run Spring Boot from the backend directory. Add these settings to the repository root .env, replacing existing entries with the same names.

```dotenv
INGEST_ENABLED=false
KNOWLEDGE_SYNC_ENABLED=true
KNOWLEDGE_SYNC_MAX_FILES=25
KNOWLEDGE_PATH=../knowledge/samples
```

The default is off. Enable exactly one ingestion mode. Remove any old command-line override for ingest.enabled. To use the original single-file runner, disable folder sync before enabling INGEST_ENABLED again.

The runner looks once at startup. It processes regular .md, .txt and .pdf files directly inside the selected folder, in name order. It skips dot-prefixed and tilde-prefixed names, symbolic links and subdirectories. Hidden attributes alone do not exclude files. Too many candidates or a missing folder stops startup before processing. A file that fails during ingestion is reported and later files still run. Review the final counts and fix any failures. A file count cap does not limit pages, bytes or embedding costs.

The existing ingestion service decides which files are new, changed or unchanged. Each file is independent. Run with the sample profile first. With the unchanged profile already indexed, expect one skipped item if that is the only sample. Add one approved sample, restart, then edit it and restart to see inserted and updated counts. There is no continuous watcher.

## Data boundaries

Only include content approved for public answers and processing by your embedding provider. Git ignore rules do not restrict what the chatbot can retrieve. Use a dedicated database for each portfolio. The current retrieval query searches all matching-model chunks in that database. Changing the folder does not isolate owners. Identical filenames can replace each other. Renamed, removed or failed documents can leave old content searchable. This feature never prunes missing sources. Keep the Alex demo in its own database when switching to a personal profile.

## Verification

From `backend`, run `./mvnw -Dtest=KnowledgeFolderSyncTest test` (Windows PowerShell uses `.\mvnw.cmd`). The tests use temporary directories and a stand-in for document ingestion, with no live model calls. Check the real startup summary separately.
