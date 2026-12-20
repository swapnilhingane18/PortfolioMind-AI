# Start a local-only cross-origin demo against the existing, already running pgvector service.
& {
    $ErrorActionPreference = 'Stop'
    Push-Location (Split-Path -Parent $PSScriptRoot)
    $names = @('BACKEND_HOST_PORT','WIDGET_ALLOWED_ORIGINS','MEMORY_CLEANUP_ENABLED',
        'KNOWLEDGE_SYNC_ENABLED','WIDGET_KNOWLEDGE_DIR','MEMORY_ENABLED')
    $saved = @{}
    foreach ($name in $names) { $saved[$name] = [Environment]::GetEnvironmentVariable($name, 'Process') }
    try {
        $env:BACKEND_HOST_PORT = '8082'
        $env:WIDGET_ALLOWED_ORIGINS = 'http://127.0.0.1:5501'
        $env:MEMORY_CLEANUP_ENABLED = 'false'
        $env:KNOWLEDGE_SYNC_ENABLED = 'false'
        $env:WIDGET_KNOWLEDGE_DIR = './knowledge/samples'
        $env:MEMORY_ENABLED = 'true'
        $dc = @('compose','-f','compose.yaml','-f','compose.backend.yaml','--profile','preview')
        docker @dc config --quiet
        if ($LASTEXITCODE -ne 0) { throw 'Compose validation failed. Check your .env and Compose files.' }
        $running = docker @dc ps --status running --services
        if ($LASTEXITCODE -ne 0 -or $running -notcontains 'pgvector') {
            throw 'Start pgvector first from the repository root with docker compose up -d --wait pgvector'
        }
        docker @dc up -d --build --no-deps --wait backend widget-preview
        if ($LASTEXITCODE -ne 0) { throw 'Startup failed. Inspect the backend logs and check ports 8082 and 5501.' }
        $base = 'http://127.0.0.1:8082'
        $db = Invoke-RestMethod "$base/api/health/database" -TimeoutSec 10
        if ($db.status -ne 'UP' -or $db.pgvector -ne 'ENABLED') { throw 'Database health check failed.' }
        $site = $env:WIDGET_ALLOWED_ORIGINS
        $headers = @{
            Origin = $site
            'Access-Control-Request-Method' = 'POST'
            'Access-Control-Request-Headers' = 'content-type,x-conversation-token'
        }
        $uri = "$base/api/conversations/00000000-0000-0000-0000-000000000000/chat"
        $ok = Invoke-WebRequest -UseBasicParsing -Method Options -Uri $uri -Headers $headers -TimeoutSec 10
        if ($ok.Headers['Access-Control-Allow-Origin'] -ne $site -or
            ($ok.Headers['Access-Control-Allow-Headers'] -join ',') -notmatch 'x-conversation-token') {
            throw 'The preview site was not allowed to send the conversation token.'
        }
        $headers.Origin = 'https://unlisted.example'
        $denied = $false
        try {
            $null = Invoke-WebRequest -UseBasicParsing -Method Options -Uri $uri -Headers $headers -TimeoutSec 10
        } catch {
            if ([int]$_.Exception.Response.StatusCode -ne 403) { throw }
            $denied = $true
        }
        if (!$denied) { throw 'Unexpected CORS response for the unlisted site.' }
        $null = Invoke-WebRequest -UseBasicParsing -Uri "$base/portfoliomind/widget.js" -TimeoutSec 10
        $null = Invoke-WebRequest -UseBasicParsing -Uri $site -TimeoutSec 10
        Write-Host "PASS: database, allowed and rejected preflights, widget and preview site"
        Write-Host "Open $site"
    } finally {
        foreach ($name in $names) { [Environment]::SetEnvironmentVariable($name, $saved[$name], 'Process') }
        Pop-Location
    }
}
