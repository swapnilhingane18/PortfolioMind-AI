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
        docker @dc up --build --wait resume-api
        if ($LASTEXITCODE -ne 0) { throw 'Check Docker Desktop, RESUME_HOST_PORT and the resume-api logs.' }
        $address = docker @dc port resume-api 8080
        if ($LASTEXITCODE -ne 0 -or $address -isnot [string] -or $address -notmatch '^127\.0\.0\.1:[0-9]+$') {
            throw 'Expected a single loopback address for the owner editor.'
        }
        $base = "http://$address"
        $page = Invoke-WebRequest "$base/owner/resume" -TimeoutSec 4 -UseBasicParsing -MaximumRedirection 0
        if ($page.StatusCode -ne 200) { throw 'Owner editor unavailable.' }
        Write-Host "Owner editor opening. After publishing, use $base/portfoliomind/ask.html"
        Start-Process -FilePath "$base/owner/resume#token=$env:RESUME_OWNER_TOKEN"
    } finally {
        [Environment]::SetEnvironmentVariable('RESUME_OWNER_TOKEN', $oldToken, 'Process')
        Pop-Location
    }
}
