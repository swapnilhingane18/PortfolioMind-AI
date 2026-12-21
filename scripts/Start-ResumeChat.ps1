& {
    $ErrorActionPreference = 'Stop'
    Push-Location (Split-Path -Parent $PSScriptRoot)
    $oldToken = $env:RESUME_OWNER_TOKEN
    try {
        $bytes = New-Object byte[] 32
        $rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
        try { $rng.GetBytes($bytes) } finally { $rng.Dispose() }
        $env:RESUME_OWNER_TOKEN = [BitConverter]::ToString($bytes).Replace('-', '').ToLowerInvariant()
        $dc = @('compose','-p','portfoliomind-resume','-f','compose.resume.yaml')
        docker @dc config --quiet
        if ($LASTEXITCODE -ne 0) { throw 'Check Docker Desktop and your root .env settings.' }
        docker @dc up -d --build resume-api
        if ($LASTEXITCODE -ne 0) { throw 'Check Docker Desktop and port 8085.' }
        $base = 'http://127.0.0.1:8085'
        for ($attempt = 0; $attempt -lt 45; $attempt++) {
            Start-Sleep -Seconds 2
            try {
                $db = Invoke-RestMethod "$base/api/health/database" -TimeoutSec 4
                if ($db.status -ne 'UP' -or $db.pgvector -ne 'ENABLED') { continue }
                $page = Invoke-WebRequest "$base/owner/resume" -TimeoutSec 4 -UseBasicParsing
                if ($page.StatusCode -ne 200) { continue }
            } catch { continue }
            Write-Host "Owner editor opening. After publishing, use $base/portfoliomind/ask.html"
            Start-Process -FilePath "$base/owner/resume#token=$env:RESUME_OWNER_TOKEN"
            return
        }
        throw 'Check docker compose -f compose.resume.yaml logs --tail 40 resume-api'
    } finally {
        [Environment]::SetEnvironmentVariable('RESUME_OWNER_TOKEN', $oldToken, 'Process')
        Pop-Location
    }
}
