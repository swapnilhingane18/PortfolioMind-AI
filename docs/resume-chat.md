# Manage your chatbot from a resume

Each installation serves one portfolio. The owner controls what is indexed. Visitors only need the chat link. This mode is separate from the Alex sample and file-based profile.

## Owner token

Use a password manager to generate **64 random lowercase hex characters** for `RESUME_OWNER_TOKEN`. Alternatively, run `openssl rand -hex 32` in a private terminal or use Windows PowerShell below. Store the result in the root `.env`. Keep it out of HTML, screenshots and shared logs.

```powershell
$bytes = New-Object byte[] 32
$rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
try { $rng.GetBytes($bytes) } finally { $rng.Dispose() }
[BitConverter]::ToString($bytes).Replace('-', '').ToLowerInvariant()
```

## Start the editor

Follow the [Docker Compose quick start](../README.md#quick-start-with-docker-compose) to set the three required values. From the repository root, run

```sh
docker compose -f compose.resume.yaml up --build --wait
```

Open [the editor](http://127.0.0.1:8085/owner/resume) and enter the token. Replace 8085 with `RESUME_HOST_PORT` if you changed it. To rotate access, generate a new token, update only `RESUME_OWNER_TOKEN` and rerun the startup command. Shell variables override `.env`, so clear any previous exported token first.

### Optional Windows launcher

With Docker Desktop and PowerShell you can still use the launcher with only `GEMINI_API_KEY` and `DB_PASSWORD` configured.

```powershell
.\scripts\Start-ResumeChat.ps1
```

The launcher generates a temporary owner token, overriding the configured one for that launch. It opens the editor with a private link whose fragment is removed after loading. Refreshing clears the token. Rerun the launcher to generate another or use the Compose command above to restore the configured token. Both workflows share the same indexed data.

## Review and publish

1. Open the editor to load your last published text and settings. Edit the text directly or import a text-based PDF (up to 12 pages), UTF-8 TXT or Markdown file, up to 1 MiB. For scans or DOCX, paste the text or export a searchable PDF.
2. Review the extracted text. Correct reading order and remove private contact details, addresses and confidential information. Use at most 20,000 characters. Keep names and headings with their relevant facts.
3. Choose a chatbot name, theme, color and welcome message. These settings are public. Confirm and select **Publish & open chatbot**. PostgreSQL stores the approved text, settings, chunks, vectors and hash together. The application does not archive the original file or save unpublished drafts to the database.
4. In **Owner preview**, select **Edit profile** to revise the draft or **Visitor view** to test the standalone chat. A failed publish keeps the draft open and leaves the last publication intact. Locking, refreshing or closing the editor clears the token and unsaved edits.

Publishing changed text sends it to Gemini for embedding and expires previous sessions. Old messages remain stored until cleanup. Already open tabs may still show earlier replies. Changing only the settings with an unchanged index skips embedding and keeps active chats.

Older installations stored overlapping chunks. The editor recovers the words when possible. Check line breaks before republishing. If recovery is unavailable, paste your saved copy. Loading the editor never changes the index.

## Embed the chatbot

In **Embed on your site**, enter the public HTTPS origin serving the chatbot. Select **Copy embed code** and paste the snippet before the closing `</body>` tag on the portfolio. A loopback URL works for local testing only. For a different website origin, include that exact website origin in `WIDGET_ALLOWED_ORIGINS` and rerun the Compose command. Existing `data-title`, `data-welcome`, `data-accent` and `data-theme` attributes override the saved settings. Omit them to pick up changes on page reload.

## Deployment boundary

The editor runs only when explicitly enabled. Reading profile text, extracting an upload and publishing require the owner token. Keep `/owner/*` private. For an external portfolio, expose `/portfoliomind/widget.js`, `GET /api/widget/config` and the conversation routes over HTTPS. The config returns only public chatbot settings. Give each owner a separate installation. Anyone with access to the chat may learn details from the approved text.

Local chat URL: http://127.0.0.1:8085/portfoliomind/ask.html

To stop this stack and keep the volume, run `docker compose -p portfoliomind-resume -f compose.resume.yaml down`.
