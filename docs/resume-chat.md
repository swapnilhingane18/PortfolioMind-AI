# Manage your chatbot from a resume

Each installation serves one portfolio. The owner controls what is indexed. Visitors only need the chat link. This mode is separate from the Alex sample and file-based profile. It needs the personal preview page at `backend/src/main/resources/static/portfoliomind/ask.html`.

## Windows quick start

Use Docker Desktop with Linux containers. In a new checkout, copy `.env.example` to `.env` only if missing. Set your own `GEMINI_API_KEY` and `DB_PASSWORD` in that file. Never put either value in HTML.

From the repository root, run

```powershell
.\scripts\Start-ResumeChat.ps1
```

The launcher generates a fresh owner token and opens the local editor. Keep the launch link private. Its fragment is removed after loading. Refreshing the page loses the token, so rerun the launcher to reopen it. This rotates the token and keeps indexed data.

1. Choose your own text-based PDF (up to 12 pages), UTF-8 TXT or Markdown file, up to 1 MiB. For scans or DOCX, paste the text or export a searchable PDF.
2. Review the extracted text. Correct reading order and remove private contact details, addresses and confidential information. Use at most 20,000 characters. Keep names and headings with their relevant facts.
3. Confirm and publish. The approved text goes to Gemini for embeddings. The app stores text chunks, vectors and a hash in the dedicated PostgreSQL volume. It does not archive the original upload.
4. After **Publish & open chatbot** succeeds, the same tab shows the chatbot in **Owner preview**. Select **Edit profile** to return to the draft, revise it and publish again. **Visitor view** opens the standalone chat without editing controls. Closing or refreshing the editor clears the in-memory draft and token. Keep a local copy of your approved text for future edits. An unchanged profile also opens directly. If publishing fails, the editor keeps your draft. Ask about a specific project and a fact that is absent from the profile. Check responses against the approved text.

To update the profile, upload another complete document or paste a complete replacement. Changed content replaces the existing profile, expires previous sessions and leaves stored messages in the database. Already open tabs may still display earlier replies. Close those tabs and start fresh. Identical content with matching chunks skips embedding. An extraction or embedding error leaves the old index in place. Keep your own source copy for future edits.

## Run on macOS or Linux

From the project root with Docker Compose, OpenSSL and the same .env file, run

```sh
export RESUME_OWNER_TOKEN=$(openssl rand -hex 32)
docker compose -p portfoliomind-resume -f compose.resume.yaml up -d --build
```

After startup open http://127.0.0.1:8085/owner/resume and paste the value of `RESUME_OWNER_TOKEN` in the password field from a private terminal. Clear the variable after use. Never share it.

## Deployment boundary

The editor runs only when explicitly enabled. Its POST endpoints require an owner token. This Compose file binds to loopback. Do not forward `/owner/*` through a public proxy. For an external portfolio, expose only the widget and conversation routes over HTTPS, set the website origin as documented in the README and point the widget at that backend. Each owner should have a separate installation. Anyone with access to the chat may learn details from the approved text.

Local chat URL: http://127.0.0.1:8085/portfoliomind/ask.html

To stop this stack and keep the volume, run `docker compose -p portfoliomind-resume -f compose.resume.yaml down`.
