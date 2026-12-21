# PortfolioMind AI

A Java portfolio chatbot that answers questions from indexed documents and handles follow-ups. The included demo uses a fictional developer, Alex Morgan.

## Run the sample on Windows

Use Docker Desktop with Linux containers, PowerShell and a Gemini API key. From the repository root, prepare local settings once.

```powershell
if (!(Test-Path .env)) { Copy-Item .env.example .env }
notepad .env
```

Set `GEMINI_API_KEY` and a dedicated `DB_PASSWORD`. Use a chat model available to your account. If you already use the development database, leave its password unchanged. Keep secrets out of Git. Check that `knowledge/samples/profile.md` contains only demo information before starting. Indexing and chat requests send data to Gemini and can consume quota.

```powershell
.\scripts\Start-IsolatedDemo.ps1
```

After PASS, open [the sample portfolio](http://127.0.0.1:8083/portfoliomind/demo.html). Ask “What are Alex Morgan’s technical skills?” and then “Which of those are Java backend technologies?” Look for Java and Spring Boot and a reference to profile.md.

The script starts a separate Compose project with a dedicated database and a read-only mount for one file. It checks database health, the current file hash, the embedding model and vector dimensions. A passing check confirms indexing. Answer quality still depends on retrieval and generation.

To stop the demo and retain its data, run

```powershell
docker compose -p portfoliomind-sample -f compose.sample.yaml down
```

## Use your own profile

Use the same root `.env` setup above with your own Gemini key and database password. Use Docker Compose 2.24.4 or newer. You can skip running Alex's sample.

1. Create `knowledge/private/profile.md` with your name, skills and project details. Use only information suitable for public answers. Git ignores this folder, but the profile is sent to Gemini for embedding and retrieved text can appear in answers.
2. Run the command below. It mounts only this file, uses a separate database volume and checks the stored file hash and vectors. Run it again after editing the profile.
3. Open [your assistant](http://127.0.0.1:8084/portfoliomind/ask.html) after PASS. Ask about one project and check the answer against the file. The old demo page still shows Alex's static content, so use the linked page for your personal preview.

```powershell
.\scripts\Start-IsolatedDemo.ps1 -Personal
```

To stop this instance and retain data, run

```powershell
docker compose -p portfoliomind-profile -f compose.sample.yaml -f compose.profile.yaml down
```

### Embed the widget

After hosting the backend over HTTPS, replace the example URL and name below. On a different origin, set `WIDGET_ALLOWED_ORIGINS=https://your-portfolio.example` in the backend's root .env and recreate the API. Use the exact website origin with no path. For a single domain you can use a relative script URL. Never put your Gemini key in HTML.

```html
<script defer src="https://your-api.example/portfoliomind/widget.js"
  data-owner="Your Name" data-title="Ask me" data-label="Ask AI"></script>
```

The script uses the backend serving it. Each person reusing this project should run their own backend and database. Changing the label does not change the indexed profile. Local ports are bound to loopback. Public hosting requires a separate HTTPS deployment.

## How a question becomes an answer

1. The loader reads text from Markdown, TXT or text-based PDFs. The ingestion service chunks the text and stores Gemini embeddings in PostgreSQL with pgvector.
2. A follow-up can use recent conversation turns to clarify the question. Semantic search ranks chunks by cosine similarity, with a default threshold of 0.60 and up to five results.
3. The RAG service returns a fallback when retrieval is empty. Otherwise it sends the question and context to the chat model. Retrieved filenames describe search results and do not guarantee support for every claim.
4. The widget uses a conversation ID and owner token. Keep tokens private. Chats are stored in PostgreSQL. Access expires after 24 hours by default. Scheduled deletion is disabled by default, so expired records may remain.

## Development and testing

The backend uses Java 21, Spring Boot, Spring AI, JDBC and Flyway. For a local Maven build with the wrapper, use the backend directory so Spring can find the root .env file.

```powershell
Set-Location backend
.\mvnw.cmd verify
```

Some integration tests require opt-in flags and live services. [CI](.github/workflows/portfoliomind-ci.yml) builds Docker, starts a disposable database, checks health and widget delivery, then runs Maven with conversation and cleanup checks enabled. Live Gemini tests are separate.

For a widget served from a different origin, see [Docker and CORS](docs/docker-widget.md). That preview uses the development database. Switching folders or removing files does not remove previously indexed rows. Keep private and public data separate.

## Before public deployment

Use a dedicated database containing only approved content. Set an AI usage budget, choose a retention policy, review exposed routes and configure HTTPS. The local demo binds to loopback. See [API limits and cleanup](docs/api-limits-and-cleanup.md) for operational settings.
