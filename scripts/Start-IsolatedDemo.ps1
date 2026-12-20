& {
    $ErrorActionPreference = 'Stop'
    Push-Location (Split-Path -Parent $PSScriptRoot)
    try {
        $dc = @('compose','-p','portfoliomind-sample','-f','compose.sample.yaml')
        $profileFile = Get-Item -LiteralPath '.\knowledge\samples\profile.md'
        if ($profileFile.PSIsContainer -or $profileFile.Length -eq 0 -or
            ($profileFile.LinkType -eq "SymbolicLink")) {
            throw 'Use a regular local sample profile.'
        }
        $hash = (Get-FileHash -LiteralPath $profileFile.FullName -Algorithm SHA256).Hash.ToLowerInvariant()
        docker @dc config --quiet
        if ($LASTEXITCODE -ne 0) { throw 'Check Docker Compose and root .env settings.' }
        docker @dc up -d --build --force-recreate sample-api
        if ($LASTEXITCODE -ne 0) { throw 'Sample startup failed. Check Docker and port 8083.' }
        $sql = @"
SELECT (SELECT count(*) FROM documents) = 1
   AND count(*) > 0
   AND bool_and(d.source = 'profile.md' AND d.file_hash = '$hash'
                AND c.embedding_model = 'gemini-embedding-001'
                AND vector_dims(c.embedding) = 768)
FROM documents d JOIN document_chunks c ON c.document_id = d.id;
"@
        $base = 'http://127.0.0.1:8083'
        $deadline = (Get-Date).AddSeconds(120)
        do {
            Start-Sleep -Seconds 2
            $running = docker @dc ps --status running --services
            if ($LASTEXITCODE -ne 0 -or $running -notcontains 'sample-api') { break }
            try { $health = Invoke-RestMethod "$base/api/health/database" -TimeoutSec 4 }
            catch { continue }
            if ($health.status -ne 'UP' -or $health.pgvector -ne 'ENABLED') { continue }
            $ready = docker @dc exec -T sample-db psql -X -U sample_user -d sample_ai -At -v ON_ERROR_STOP=1 -c $sql
            if ($LASTEXITCODE -ne 0) { throw 'Could not verify the sample database.' }
            if ($ready -eq 't') {
                Write-Host "PASS: sample profile and 768-dimensional embeddings verified."
                Write-Host "$base/portfoliomind/demo.html"
                return
            }
        } while ((Get-Date) -lt $deadline)
        throw 'Sample not ready. Inspect docker compose -p portfoliomind-sample -f compose.sample.yaml logs --tail 40 sample-api'
    } finally { Pop-Location }
}
