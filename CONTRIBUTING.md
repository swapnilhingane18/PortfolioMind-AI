# Contributing to PortfolioMind AI

Start with a reproducible problem, a clear improvement or a documentation correction. For security concerns, use the [private reporting guidance](SECURITY.md). The [proposed MIT license](LICENSE.proposed.md) is awaiting owner approval.

## Choose a workflow

- **Documentation** — Check commands, links, environment variable names and defaults against the current source. State what you verified.
- **Backend** — Use JDK 21 and the Maven Wrapper in [backend](backend). Follow the controller, service and JDBC repository boundaries. Add a new [Flyway migration](backend/src/main/resources/db/migration) for schema changes. Leave migrations already applied to existing databases intact.
- **Editor and widget** — The [owner editor](backend/src/main/resources/owner/editor.html) and [visitor assets](backend/src/main/resources/static/portfoliomind) use plain HTML, CSS and JavaScript. Keep owner access checks on the server. Render user and model text as text, including titles, filenames and error messages.

Create a focused branch from the intended base. Keep unrelated edits out of your commits. Use synthetic profiles and disposable databases. The [local quick start](README.md#quick-start-with-docker-compose) explains the owner installation. Publishing and chat can call Gemini.

## Run relevant checks

From a clean development checkout, use a placeholder `GEMINI_API_KEY` for tests that stub model calls. Spring can import the repository's `.env` when running from `backend`. Keep startup ingestion, folder sync and scheduled cleanup disabled in the test environment. The wrapper may download Maven and dependencies on the first run.

From the repository root on macOS or Linux, run

```sh
cd backend
GEMINI_API_KEY=ci-placeholder sh ./mvnw -B -ntp verify
```

From the repository root on Windows, use a fresh PowerShell session

```powershell
Set-Location backend
$env:GEMINI_API_KEY = 'ci-placeholder'
.\mvnw.cmd -B -ntp verify
```

The placeholder applies to the current PowerShell session. Close that session before using the real application. The default suite skips opt-in integrations. Review the test summary for skipped checks.

| Additional check | Requirements |
| --- | --- |
| `-DliveConversation=true -DliveCleanup=true` | Disposable migrated PostgreSQL database with pgvector. These are the flags used in [CI](.github/workflows/portfoliomind-ci.yml). |
| `-DliveDatabase=true` | Disposable migrated database. Export `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USERNAME` and `DB_PASSWORD` in the process environment because these tests read them directly. |
| `-DliveProfile=true` | Disposable migrated `resume_ai` database with pgvector and the V3 schema. The [profile tests](backend/src/test/java/com/swapnil/portfolioai/owner/PublishedProfileIntegrationTest.java) use temporary tables and mock embeddings. |
| `-DliveEmbeddings=true`, `-DliveIngestion=true` or `-DliveSemanticSearch=true` | Review the test and its data first. These checks can send content to Gemini and consume quota. Keep them off unless you intend to use a real account. |

Pass flags before `verify` and quote each `"-D..."` argument in PowerShell. The owner Compose file keeps PostgreSQL internal. Use an isolated, host-accessible test database for host Maven runs. Test configuration disables Flyway by default. CI starts the packaged application to migrate its database before running JDBC tests.

For widget or Compose changes, run the applicable checks from the repository root. The first needs Node.js. The second expects the three [quick-start settings](README.md#quick-start-with-docker-compose).

```sh
node --check backend/src/main/resources/static/portfoliomind/widget.js
docker compose -f compose.resume.yaml config --quiet
```

## Review a change

- Add regression coverage for the behavior you changed, including a failure case. For retrieval changes, check a supported question, a missing fact and a follow-up.
- For owner changes, check that missing or wrong credentials fail, a failed update preserves the previous profile, and public settings exclude profile text.
- For browser changes, check a narrow viewport, keyboard navigation and the copied snippet on a second origin. Use the [widget preview guide](docs/docker-widget.md) to understand which database the preview shares.
- Inspect `git diff --check` and `git diff --cached` before committing. Exclude secrets, private documents, chat records, generated files and rendered Compose output.

In a pull request, explain the behavior change, affected configuration or migrations, tests run and checks skipped. Include sanitized screenshots for visual changes. Describe any data compatibility risks and how an operator can recover.
