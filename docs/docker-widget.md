# Run the widget on a separate website

The local preview uses a second HTTP origin. It is for a developer laptop with Docker Desktop in Linux container mode. It does not publish the portfolio.

## Existing installation

Keep the existing root .env and the same database credentials. Run from the repository root in PowerShell.

```powershell
.\scripts\Start-WidgetPreview.ps1
```

The script requires the Compose pgvector service already running. It builds the backend, starts just the backend and preview, and checks database health, both CORS outcomes and static assets. It sets temporary overrides for the script, disables ingestion and scheduled cleanup in the preview backend, and restores environment values on exit. The existing database and normal Flyway migrations are shared. The checks make no paid model calls. Sending a chat message uses your Gemini account.

Open http://127.0.0.1:5501 exactly. Using localhost instead changes the origin. The demo expects Alex Morgan's sample profile to be the only portfolio indexed. If using a different knowledge base, change the preview copy and the data-owner setting before sharing. The preview uses the conversations API. The first message creates a conversation and uses a custom token header. The delete button permanently removes that conversation.

Inspect the backend and stop only the two preview services:

```powershell
docker compose -f compose.yaml -f compose.backend.yaml --profile preview logs --tail 60 backend
docker compose -f compose.yaml -f compose.backend.yaml --profile preview stop widget-preview backend
```

## Backend only

For a new clone, set DB_PASSWORD and GEMINI_API_KEY in the root .env and choose a free DB_PORT. Configure the following as needed.

```dotenv
BACKEND_HOST_PORT=8082
WIDGET_ALLOWED_ORIGINS=https://your-portfolio.example
WIDGET_KNOWLEDGE_DIR=./knowledge/samples
KNOWLEDGE_SYNC_ENABLED=false
```

Enable sync only to index approved material. Mount a single dedicated folder. It must exist and be readable by container UID 10001. The container uses /app/knowledge and pgvector:5432 regardless of the host's DB_PORT and KNOWLEDGE_PATH. The preview script expects the sample folder. The database is not partitioned by portfolio.

```powershell
docker compose -f compose.yaml -f compose.backend.yaml up -d --build --wait backend
```

The runtime uses Java 21. Maven compiles main sources through the wrapper in a build stage. Tests run separately. The build context is backend only. Secrets are supplied at runtime through Compose. Do not share rendered Compose output. Use config --quiet to validate the files.

## Embed

Once a public HTTPS backend is deployed, put this line before the portfolio page's closing body tag. Replace the example domain with the backend address.

```html
<script defer src="https://api.example.com/portfoliomind/widget.js" data-title="Ask Swapnil AI" data-owner="Swapnil Hingane" data-label="Ask AI"></script>
```

The widget discovers the API on the origin serving widget.js. For a separately hosted script, set data-api to the complete conversations endpoint. WIDGET_ALLOWED_ORIGINS accepts comma-separated exact origins, including scheme and non-default ports, without trailing slashes. It defaults to an empty list. Only conversation routes and `GET /api/widget/config` opt in. The [owner editor](resume-chat.md#embed-the-chatbot) generates a snippet that loads the published name, theme, color and welcome message.

CORS controls which browser origins can read responses. Conversation ownership checks and rate limits remain necessary. Code on the embedding website can access its session storage, so use only trusted sites. This setup is local only, with no production TLS or reverse proxy configuration.
