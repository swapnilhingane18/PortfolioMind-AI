# Run from the PortfolioMind-AI root after starting Spring Boot.
# Uses the Alex Morgan sample profile and makes two real RAG requests.
& {
    $ErrorActionPreference = 'Stop'
    $base = 'http://127.0.0.1:8080/api/conversations'
    $session = Invoke-RestMethod -Method Post -Uri $base -TimeoutSec 10
    if (!$session.conversationId -or !$session.ownerToken) { throw 'Missing session credentials.' }
    $url = "$base/$($session.conversationId)"
    $headers = @{ 'X-Conversation-Token' = $session.ownerToken }

    function Assert-ConversationHidden($requestHeaders) {
        try {
            $null = Invoke-RestMethod -Uri "$url/messages" -Headers $requestHeaders -TimeoutSec 10
        } catch {
            if ([int]$_.Exception.Response.StatusCode -eq 404) { return }
            throw
        }
        throw 'Expected the server to deny access.'
    }

    try {
        Assert-ConversationHidden @{ 'X-Conversation-Token' = ('pm_' + ('a' * 64)) }
        Write-Host 'PASS: wrong token denied'
        $questions = @(
            'What are the technical skills of Alex Morgan?'
            'Which of those are Java backend technologies?'
        )
        $answers = @()
        foreach ($q in $questions) {
            $body = @{ message = $q } | ConvertTo-Json -Compress
            $answer = Invoke-RestMethod -Method Post -Uri "$url/chat" -Headers $headers -ContentType 'application/json' -Body $body -TimeoutSec 65
            Write-Host $q
            Write-Host $answer.reply
            Write-Host ('Sources: ' + ($answer.sources.source -join ', '))
            $answers += $answer
        }
        $history = Invoke-RestMethod -Uri "$url/messages" -Headers $headers -TimeoutSec 10
        if ($history.Count -ne 4 -or ($history.role -join ',') -ne 'USER,ASSISTANT,USER,ASSISTANT') {
            throw 'Expected two complete exchanges. Check MEMORY_WINDOW_SIZE is at least 4.'
        }
        foreach ($i in 0,1) {
            if ($history[2*$i].content -ne $questions[$i] -or $history[2*$i+1].content -ne $answers[$i].reply) {
                throw 'Saved history does not match the chat.'
            }
        }
        Write-Host 'PASS: both exchanges saved in order'
        foreach ($answer in $answers) {
            if (!($answer.sources | Where-Object { $_.source -match '(^|[\\/])profile\.md$' })) {
                throw 'Expected profile.md as evidence. Check the sample and retrieval scores.'
            }
        }
        if ($answers[1].reply -notmatch 'Spring Boot') {
            throw 'Review follow-up answer. Expected Spring Boot.'
        }
        Write-Host 'PASS: both replies cite profile.md and the follow-up mentions Spring Boot'
    } finally {
        $null = Invoke-RestMethod -Method Delete -Uri $url -Headers $headers -TimeoutSec 10
        Assert-ConversationHidden $headers
        Write-Host 'PASS: temporary conversation deleted and inaccessible'
    }
}
