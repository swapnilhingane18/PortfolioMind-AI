# Security and privacy

## Report a vulnerability privately

Do not post sensitive details in an issue, discussion or pull request. If this repository offers **Security → Report a vulnerability**, use that private form. Otherwise, contact the maintainer through a verified private channel. If none is available, request a private contact without describing the vulnerability. This project has no published security mailbox or response-time commitment.

Include the affected commit, installation mode, relevant configuration names, expected behavior, observed impact and minimal steps using synthetic data. Remove tokens, API keys, passwords, resumes, conversation contents and identifying logs. Test only systems you control or have permission to test.

## Separate owner and visitor access

The [owner Compose stack](compose.resume.yaml) binds the API to loopback and keeps PostgreSQL internal. Keep the editor on a private connection. If you publish the widget behind an HTTPS proxy, restrict public access to the routes needed by that integration.

| Purpose | Routes and access |
| --- | --- |
| Load the widget | `GET /portfoliomind/widget.js` and `GET /api/widget/config`. The config exposes the published name, theme, color and welcome message. |
| Start a conversation | `POST /api/conversations` returns a session ID and its token. |
| Use a conversation | `POST /api/conversations/{id}/chat`, `GET /api/conversations/{id}/messages` and `DELETE /api/conversations/{id}` use `X-Conversation-Token`. |
| Manage the profile | Keep `/owner/*` private. The editor page contains the sign-in form. Reading the published text, extracting files and publishing require `X-Owner-Token`. |

The widget does not need the general chat, direct RAG or health endpoints. The application disables `/api/chat` in resume mode. Allow only the required routes at the proxy.

Set `WIDGET_ALLOWED_ORIGINS` to exact trusted website origins. Browser origin checks do not authenticate a visitor. Scripts on the embedding site can access that site's session storage, including the widget conversation token. Embed only on sites you trust.

## Handle sensitive data

- Keep `.env`, owner launch links and backups private. Avoid logging request bodies, token headers and full provider errors. Use `docker compose -f compose.resume.yaml config --quiet` to validate without printing resolved values.
- Review extracted text before publishing. The application sends approved chunks to Gemini for embeddings. Retrieval and generation can send visitor questions, profile passages and recent chat context. Treat all published profile facts as discoverable.
- Use one database per portfolio. The file-based workflow can retain previously indexed material after the source is removed. See [knowledge sync](docs/knowledge-sync.md).
- PostgreSQL stores approved text, embeddings and chat messages. Session expiry limits access. The owner stack disables scheduled deletion. Review [retention and request limits](docs/api-limits-and-cleanup.md) and protect database backups accordingly.

## Respond to exposure

1. Restrict access to the affected installation. Preserve a minimal, redacted record of the incident.
2. Revoke exposed Gemini keys with the provider. For an exposed owner token, generate a [new token](docs/resume-chat.md#owner-token), update the active configuration and recreate the API using the quick-start command. Check for exported variables overriding `.env`.
3. If a database password leaked, rotate the actual database role password and update the application configuration together. Editing `.env` alone does not change the password inside an initialized volume.
4. If private material was published, remove it and republish the reviewed text. Inspect stored chats, backups, logs and provider exposure separately. Replacing a profile cannot recall earlier responses.
5. Verify that old credentials fail and authorized access still works before restoring public traffic.
