$stdin = [Console]::In.ReadToEnd()
$hookInput = $stdin | ConvertFrom-Json
$cmd = $hookInput.tool_input.command

if (-not $cmd -or $cmd -notmatch 'git commit') {
    exit 0
}

$staged = git diff --cached --name-only 2>$null
if (-not $staged) {
    exit 0
}

$staged = $staged -split "`n" | Where-Object { $_ }
$touchesApi = $staged | Where-Object { $_ -like 'Api/*' }
$touchesClient = $staged | Where-Object { $_ -like 'Client/trackmate/*' }

$failures = @()

if ($touchesApi) {
    dotnet build Api\TrackMate.slnx | Out-Null
    if ($LASTEXITCODE -ne 0) {
        $failures += "dotnet build Api\TrackMate.slnx failed"
    }
}

if ($touchesClient) {
    Push-Location Client\trackmate
    # --no-fatal-infos: repo has ~75 pre-existing info-level lints (deprecation
    # notices etc.) that aren't this gate's concern; only warnings/errors block.
    flutter analyze --no-fatal-infos | Out-Null
    $analyzeExit = $LASTEXITCODE
    Pop-Location
    if ($analyzeExit -ne 0) {
        $failures += "flutter analyze failed in Client/trackmate"
    }
}

if ($failures.Count -gt 0) {
    $reason = ($failures -join '; ') + " -- fix before committing these staged changes."
    $output = @{
        hookSpecificOutput = @{
            hookEventName = "PreToolUse"
            permissionDecision = "deny"
            permissionDecisionReason = $reason
        }
    } | ConvertTo-Json -Compress
    Write-Output $output
}

exit 0
