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

1. Choose your own text-based PDF (up to 12 pages), UTF-8 TXT or Markdown file, up to 1 MiB. For scans or DOCX, paste the text or export a searchable PDF.
2. Review the extracted text. Correct reading order and remove private contact details, addresses and confidential information. Use at most 20,000 characters. Keep names and headings with their relevant facts.
3. Confirm and publish. The approved text goes to Gemini for embeddings. The app stores text chunks, vectors and a hash in the dedicated PostgreSQL volume. It does not archive the original upload.
4. After **Publish & open chatbot** succeeds, the same tab shows the chatbot in **Owner preview**. Select **Edit profile** to return to the draft, revise it and publish again. **Visitor view** opens the standalone chat without editing controls. Closing or refreshing the editor clears the in-memory draft and token. Keep a local copy of your approved text for future edits. An unchanged profile also opens directly. If publishing fails, the editor keeps your draft. Ask about a specific project and a fact that is absent from the profile. Check responses against the approved text.

To update the profile, upload another complete document or paste a complete replacement. Changed content replaces the existing profile, expires previous sessions and leaves stored messages in the database. Already open tabs may still display earlier replies. Close those tabs and start fresh. Identical content with matching chunks skips embedding. An extraction or embedding error leaves the old index in place. Keep your own source copy for future edits.

## Deployment boundary

The editor runs only when explicitly enabled. Its POST endpoints require an owner token. This Compose file binds to loopback. Do not forward `/owner/*` through a public proxy. For an external portfolio, expose only the widget and conversation routes over HTTPS, set the website origin as documented in the README and point the widget at that backend. Each owner should have a separate installation. Anyone with access to the chat may learn details from the approved text.

Local chat URL: http://127.0.0.1:8085/portfoliomind/ask.html

To stop this stack and keep the volume, run `docker compose -p portfoliomind-resume -f compose.resume.yaml down`.
