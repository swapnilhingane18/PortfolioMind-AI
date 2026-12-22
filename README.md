# PortfolioMind AI

PortfolioMind AI is a self-hosted Java chatbot that answers recruiters’ questions about your skills, experience and projects. Review your resume, customize the chatbot, then share a standalone chat page or embed the widget on your site.

**You host the application and database.** Google Gemini processes embeddings and generates replies. Publishing and chat can consume quota or incur charges. Only publish information you are comfortable sharing publicly.

[Quick start](#quick-start-with-docker-compose) · [Profile editor](#upload-and-customize) · [Embedding](#embed-on-your-website) · [Architecture](#architecture) · [Troubleshooting](#troubleshooting) · [Contributing](CONTRIBUTING.md)

## Features

- **Review before publishing.** Import a resume, remove private details and edit the published version later.
- **Ask follow-up questions.** The chatbot uses retrieved passages and recent conversation context. The widget shows source filenames when available.
- **Match your portfolio.** Choose a name, light or dark appearance, accent color and welcome message. Copy a script tag to reuse the widget.
- **Control access and usage.** Owner operations require a server-validated token. Visitor conversations have separate credentials, an expiry time and a delete control. The server limits POST requests per address and per instance.

## Quick start with Docker Compose

Use Docker with Linux containers and Compose 2.24.4 or newer. Start in the repository root. The container build supplies Java and Maven.

Copy [`.env.example`](.env.example) to `.env` **only if it does not exist**. On an existing installation, keep the current values and add missing settings. Fill in the three secrets below and keep them out of Git, browser code and screenshots.

| Required setting | What to supply |
| --- | --- |
| `GEMINI_API_KEY` | A Gemini key with access to the configured chat and embedding models |
| `DB_PASSWORD` | A unique random password. Keep the original value when reusing a database volume. |
| `RESUME_OWNER_TOKEN` | A separate 32-byte random value encoded as 64 lowercase hex characters. Use `openssl rand -hex 32` or the [PowerShell instructions](docs/resume-chat.md#owner-token). |

Run this command to build the application, initialize PostgreSQL and wait for both health checks.

```sh
docker compose -f compose.resume.yaml up --build --wait
```

Open the [owner editor](http://127.0.0.1:8085/owner/resume) and enter your owner token. The [database health endpoint](http://127.0.0.1:8085/api/health/database) should report `UP` and `ENABLED`. This check makes no Gemini request. Verify model access separately when you publish and chat.

The [owner stack](compose.resume.yaml) binds to loopback and stores data in the `resume_data` volume. Stop it with `docker compose -f compose.resume.yaml down`. Keep the volume and use the same startup command to return. Plain `docker compose up` starts the [development database](compose.yaml) only.

## Upload and customize

1. Select **Import resume** or paste your text. Use an unlocked, text-based PDF of up to 12 pages, UTF-8 TXT or Markdown. The upload limit is 1 MiB and the profile limit is 20,000 characters.
2. Check the reading order, dates and project details. Remove personal contact information, confidential client work and anything you would exclude from a public website.
3. Set the chatbot name (up to 60 characters), theme (device, light or dark), color and welcome message (up to 300 characters). Confirm consent and select **Publish & open chatbot**.
4. Open [Visitor view](http://127.0.0.1:8085/portfoliomind/ask.html). Ask about a named project, follow up with “Which tools did you use?” and ask for a detail you left out. Compare answers with the published profile.

Reopen the editor to load your last publication. Locking or refreshing discards unsaved edits. A settings-only update reuses matching embeddings and preserves active chats. See the [editor guide](docs/resume-chat.md) for older profiles, token rotation and the optional Windows launcher.

## Embed on your website

Host the visitor endpoints over HTTPS and keep `/owner/*` private. Under **Embed on your site**, enter the chatbot server origin, select **Copy embed code** and paste the result before `</body>`. Replace the example host with your own.

```html
<script defer src="https://chat.example.com/portfoliomind/widget.js"></script>
```

If the portfolio runs at `https://portfolio.example.com`, set `WIDGET_ALLOWED_ORIGINS=https://portfolio.example.com` on the chatbot server and rerun the startup command. Use exact origins including scheme and any non-default port. Omit paths and trailing slashes.

The widget loads public settings from `GET /api/widget/config` and uses `/api/conversations` for chat. Existing `data-title`, `data-theme`, `data-accent` and `data-welcome` attributes override saved settings. See the [cross-origin preview](docs/docker-widget.md) and [example site](examples/external-widget/index.html).

## Architecture

```mermaid
flowchart LR
    Owner["Portfolio owner"] -->|Token and draft| Editor["Owner editor"]
    Visitor["Recruiter or developer"] --> Widget["Chat page or embedded widget"]
    subgraph Host["Self-hosted installation"]
        API["Spring Boot API"]
        Index["Text extraction and indexing"]
        RAG["Retrieval and conversation memory"]
        DB[("PostgreSQL + pgvector")]
        API -->|Authorized import or publish| Index
        API -->|Question| RAG
        Index -->|Approved text, settings and vectors| DB
        RAG <-->|Passages and messages| DB
        DB -->|Public settings| API
    end
    Editor -->|Owner requests| API
    Widget <-->|Settings and chat| API
    Index -->|Approved chunks| Gemini["Google Gemini API"]
    Gemini -->|Embeddings| Index
    RAG <-->|Query embeddings, context and replies| Gemini
```

The application uses retrieval-augmented generation (RAG). It embeds the question, retrieves stored text and asks Gemini to answer from that context. In resume mode, it reads `profile.md` chunks from the configured embedding model in document order, including low-scoring passages. It rejects context exceeding 100 chunks or 40,000 characters across passages, including overlap. File-based search defaults to the five closest matches at or above 0.60 cosine similarity.

### Technology stack

| Layer | Implementation |
| --- | --- |
| Application | Java 21, Spring Boot MVC, Spring AI, JDBC and Maven Wrapper |
| Documents and models | Apache PDFBox, Gemini chat and embedding APIs |
| Storage | PostgreSQL 16, pgvector, Flyway migrations |
| Browser | HTML, CSS and JavaScript with a Shadow DOM widget |
| Packaging and checks | Docker Compose, JUnit, Mockito and GitHub Actions |

See [Maven dependencies](backend/pom.xml), [application settings](backend/src/main/resources/application.yaml) and [database migrations](backend/src/main/resources/db/migration).

## Configuration

The following defaults apply to `compose.resume.yaml`. Edit the root `.env` and rerun the startup command. Exported shell variables take precedence.

| Setting | Default | Effect |
| --- | --- | --- |
| `RESUME_HOST_PORT` | `8085` | Local port for the editor, visitor page and API |
| `CHATBOT_NAME` | `PortfolioMind AI` | Initial name before the owner publishes settings |
| `WIDGET_ALLOWED_ORIGINS` | Empty | Comma-separated website origins for cross-origin widget requests |
| `GEMINI_MODEL` | `gemini-3.5-flash-lite` | Chat model ID. Check availability for your account. |
| `AI_TIMEOUT_MS` / `AI_MAX_ATTEMPTS` | `10000` / `2` | SDK timeout and attempt limit |
| `AI_FALLBACK_ENABLED` | `false` | Optional second model for eligible provider failures |
| `AI_MAX_OUTPUT_TOKENS` | `2048` | Chat output token limit |
| `AI_REQUESTS_PER_MINUTE` / `AI_GLOBAL_REQUESTS_PER_MINUTE` | `30` / `120` | POST budgets per remote address and per server instance |
| `MEMORY_WINDOW_SIZE` / `MEMORY_EXPIRY_HOURS` | `10` / `24` | Recent message count (even, 2–100) and session lifetime in hours |

The owner stack uses `gemini-embedding-001` at 768 dimensions and disables file ingestion at startup. The development database and knowledge folder settings in `.env.example` apply to other workflows.

## Privacy and limitations

- The server extracts uploaded text before publication. The application does not archive the original file. Publishing stores the approved text, settings, chunks, vectors and hash in PostgreSQL.
- Gemini can receive approved passages, visitor questions and recent messages used to resolve follow-ups. Visitors may learn any published fact. Keep private material out of both profiles and chats.
- The widget keeps the conversation ID and token in tab storage when available. The database stores a token hash and chat messages. Changing indexed text expires previous sessions. **Expiry does not erase messages.** Scheduled cleanup is disabled in the owner Compose file. See [limits and retention](docs/api-limits-and-cleanup.md).
- Use one dedicated database per portfolio. Long profiles can exceed the retrieval window. Scanned PDFs need manual transcription. Answers may omit or misstate facts, and source filenames identify retrieved material without verifying individual claims.
- The local stack does not provide public TLS. Rate limits count requests, while a request may trigger multiple model calls. Set provider-side usage controls before opening chat to the public.

## Troubleshooting

| Symptom | What to check |
| --- | --- |
| Only PostgreSQL starts | Run the quick-start command with `-f compose.resume.yaml` from the repository root. |
| Port 8085 is busy | Change `RESUME_HOST_PORT`, rerun the command and update your local URLs. |
| Owner access returns 403 | Verify the active token, including lowercase hex format. The Windows launcher generates a temporary override. |
| Database fails readiness | Check `docker compose -f compose.resume.yaml ps` and the existing volume's original password. Preserve the volume. |
| Import fails or returns 413 | Check file size, page count, encoding and PDF encryption. Paste the reviewed text for scans or DOCX. |
| Publishing or chat fails | Check database health, model access, API quota and connectivity. For HTTP 429, respect `Retry-After` when present. |
| The widget loads without branding or cannot chat | Check the script host, HTTPS, the exact portfolio origin and proxy access to settings and conversation routes. |

Validate configuration privately with `docker compose -f compose.resume.yaml config --quiet`. Inspect `docker compose -f compose.resume.yaml logs --tail 60 resume-api` locally. Redact sensitive information before sharing diagnostics.

## Other workflows

The Windows sample and file-based profile use separate databases. Both require `DB_PASSWORD` and `GEMINI_API_KEY`. Starting either can send the selected file to Gemini. The launcher checks the stored hash, embedding model and vector dimensions.

| Workflow | Run from the root in PowerShell | Open after the check passes |
| --- | --- | --- |
| [Fictional Alex Morgan sample](knowledge/samples/profile.md) | `.\scripts\Start-IsolatedDemo.ps1` | [Sample portfolio](http://127.0.0.1:8083/portfoliomind/demo.html) |
| Your own `knowledge/private/profile.md` | `.\scripts\Start-IsolatedDemo.ps1 -Personal` | [File-based chat](http://127.0.0.1:8084/portfoliomind/ask.html) |

Rerun the personal command after editing the file. To stop either installation while retaining its volume, use the corresponding command.

```powershell
docker compose -p portfoliomind-sample -f compose.sample.yaml down
docker compose -p portfoliomind-profile -f compose.sample.yaml -f compose.profile.yaml down
```

For multiple files, see [knowledge folder sync](docs/knowledge-sync.md). Removing a file from the folder can leave its old chunks searchable.

## Project information

- [Contributing](CONTRIBUTING.md) covers development, tests and pull requests.
- [Security](SECURITY.md) covers private reporting and operating boundaries.
- [Release checklist](RELEASE_CHECKLIST.md) tracks local verification and pending decisions.
- Licensed under the [MIT License](LICENSE).
