# Test di run-scheduled.ps1 senza Docker: un finto "docker" in testa al PATH registra gli argomenti.
# Uso: pwsh -NoProfile -File test-run-scheduled.ps1 (exit 0 se tutti i casi passano).
# Il finto docker e' uno script sh: gira con pwsh su Linux (CI) o in WSL.
$ErrorActionPreference = 'Stop'
if ($IsWindows) { throw 'Eseguire con pwsh su Linux o in WSL: il finto docker e'' uno script sh' }
$script = Join-Path $PSScriptRoot 'run-scheduled.ps1'
$failures = [System.Collections.Generic.List[string]]::new()

function Assert([bool]$condition, [string]$message) {
    if (-not $condition) { $failures.Add($message); Write-Host "  KO $message" -ForegroundColor Red }
    else { Write-Host "  ok $message" }
}

function New-Sandbox([int[]]$exitCodes = @(0, 0)) {
    $dir = Join-Path ([System.IO.Path]::GetTempPath()) ("run-scheduled-" + [guid]::NewGuid())
    $bin = New-Item -ItemType Directory -Path (Join-Path $dir 'bin')
    foreach ($name in 'orione', 'morosa', 'out', 'logs') { New-Item -ItemType Directory -Path (Join-Path $dir $name) | Out-Null }
    Set-Content -Path (Join-Path $dir 'env') -Value 'X=1'
    Set-Content -Path (Join-Path $dir 'key') -Value 'k'
    # finto docker: una riga per invocazione in calls.txt, exit code dalla lista (uno per invocazione)
    $calls = Join-Path $dir 'calls.txt'
    $codes = ($exitCodes -join ' ')
    $sh = "#!/bin/sh`nn=`$(cat '$calls' 2>/dev/null | wc -l)`necho `"`$*`" >> '$calls'`necho `"finto output `$1`"`nprintf 'gi\303\240 aggiornati\n'`necho `"finto errore`" >&2`nset -- $codes`nshift `$n`nexit `${1:-0}`n"
    Set-Content -Path (Join-Path $bin 'docker') -Value $sh -NoNewline
    chmod +x (Join-Path $bin 'docker')
    $config = @{
        envFile   = (Join-Path $dir 'env')
        sshKey    = (Join-Path $dir 'key')
        outputDir = (Join-Path $dir 'out')
        logDir    = (Join-Path $dir 'logs')
        image     = 'vitalegi/pathfinder-ingestion-java'
        roots     = @(@{ mount = '0001'; path = (Join-Path $dir 'orione') }, @{ mount = '0002'; path = (Join-Path $dir 'morosa') })
    }
    return [pscustomobject]@{ Dir = $dir; Bin = $bin.FullName; Calls = $calls; Config = $config }
}

function Invoke-Script($sandbox, [string[]]$extra = @()) {
    $configFile = Join-Path $sandbox.Dir 'scheduled.json'
    $sandbox.Config | ConvertTo-Json -Depth 5 | Set-Content -Path $configFile
    $sep = [System.IO.Path]::PathSeparator
    $oldPath = $env:PATH
    try {
        $env:PATH = "$($sandbox.Bin)$sep$oldPath"
        & pwsh -NoProfile -File $script -ConfigFile $configFile @extra *> $null
        return $LASTEXITCODE
    } finally { $env:PATH = $oldPath }
}

function Read-Calls($sandbox) {
    if (Test-Path $sandbox.Calls) { return @(Get-Content $sandbox.Calls) } else { return @() }
}

Write-Host 'given a valid configuration, when both steps succeed'
$s = New-Sandbox @(0, 0)
$code = Invoke-Script $s
$calls = @(Read-Calls $s)
Assert ($code -eq 0) 'then the script exits with 0'
Assert ($calls.Count -eq 2) "then docker runs twice (runs: $($calls.Count))"
Assert ($calls[0] -match ' preparation /app/input /app/output' -and $calls[1] -match ' ingestion /app/input /app/output') 'then preparation runs before ingestion'
Assert ($calls[0] -like "*$(Join-Path $s.Dir 'orione'):/app/input/0001:ro*") 'then the first root is mounted as /app/input/0001, read-only'
Assert ($calls[0] -like "*$(Join-Path $s.Dir 'morosa'):/app/input/0002:ro*") 'then the second root is mounted as /app/input/0002, read-only'
Assert ($calls[0] -like "*$(Join-Path $s.Dir 'out'):/app/output *") 'then the single output folder is mounted'
Assert ($calls[0] -like "*--env-file $(Join-Path $s.Dir 'env')*") 'then the env file is passed'
Assert ($calls[0] -notmatch '--retry-failed|--limit|--prune-uploaded-assets') 'then preparation gets no optional flag by default'
Assert ($calls[1] -match 'ingestion /app/input /app/output --prune-uploaded-assets$') 'then ingestion frees the local assets of uploaded media'
$log = @(Get-ChildItem (Join-Path $s.Dir 'logs') -Filter '*.log')
Assert ($log.Count -eq 1) 'then one log file is written'
Assert ($log.Count -eq 1 -and (Get-Content -Raw $log[0].FullName) -match '=== preparation' -and (Get-Content -Raw $log[0].FullName) -match 'finto output' -and (Get-Content -Raw $log[0].FullName) -match 'finto errore') 'then the log holds the output and the errors of docker'

Write-Host 'given -RetryFailed and -Limit'
$s = New-Sandbox @(0, 0)
$code = Invoke-Script $s @('-RetryFailed', '-Limit', '5')
$calls = @(Read-Calls $s)
Assert ($calls[0] -match 'preparation /app/input /app/output --limit 5 --retry-failed') 'then preparation gets both options'
Assert ($calls[1] -match 'ingestion /app/input /app/output --limit 5 --prune-uploaded-assets$') 'then ingestion gets the limit, not --retry-failed (a preparation option)'

Write-Host 'given a preparation that fails with a blocking error'
$s = New-Sandbox @(1, 0)
$code = Invoke-Script $s
Assert ($code -eq 1) "then the script exits with the same code (exit: $code)"
Assert (@(Read-Calls $s).Count -eq 1) 'then ingestion is not started'

Write-Host 'given a mount name that would become an album'
$s = New-Sandbox
$s.Config.roots[1].mount = 'morosa'
$code = Invoke-Script $s
Assert ($code -eq 2) "then the configuration is refused (exit: $code)"
Assert (@(Read-Calls $s).Count -eq 0) 'then docker is not run'

Write-Host 'given two roots with the same mount name'
$s = New-Sandbox
$s.Config.roots[1].mount = '0001'
Assert ((Invoke-Script $s) -eq 2) 'then the configuration is refused'

Write-Host 'given a root folder that does not exist'
$s = New-Sandbox
$s.Config.roots[0].path = (Join-Path $s.Dir 'missing')
Assert ((Invoke-Script $s) -eq 2) 'then the configuration is refused'
Assert (@(Read-Calls $s).Count -eq 0) 'then docker is not run'

Write-Host 'given a console that is not UTF-8 (as Windows PowerShell 5.1), when docker prints accented text'
$s = New-Sandbox
$oldLang = $env:LANG; $oldLcAll = $env:LC_ALL
try {
    $env:LANG = 'en_US.ISO-8859-1'; $env:LC_ALL = 'en_US.ISO-8859-1'
    Invoke-Script $s | Out-Null
} finally { $env:LANG = $oldLang; $env:LC_ALL = $oldLcAll }
$log = @(Get-ChildItem -Path $s.Config.logDir -Filter '*.log')
Assert ($log.Count -eq 1 -and (Get-Content -Raw -Encoding utf8 $log[0].FullName) -match "gi$([char]0xE0) aggiornati") 'then the accents are read as UTF-8'

Write-Host 'given log files older than 60 days'
$s = New-Sandbox
$old = New-Item -ItemType File -Path (Join-Path $s.Config.logDir 'ingestion-2020-01-01_000000.log')
$old.LastWriteTime = (Get-Date).AddDays(-61)
$recent = New-Item -ItemType File -Path (Join-Path $s.Config.logDir 'ingestion-recent.log')
$recent.LastWriteTime = (Get-Date).AddDays(-10)
Invoke-Script $s | Out-Null
Assert (-not (Test-Path $old.FullName)) 'then the old ones are deleted'
Assert (Test-Path $recent.FullName) 'then the recent ones are kept'

if ($failures.Count -gt 0) { Write-Host "$($failures.Count) verifiche fallite" -ForegroundColor Red; exit 1 }
Write-Host 'Tutte le verifiche passate'
