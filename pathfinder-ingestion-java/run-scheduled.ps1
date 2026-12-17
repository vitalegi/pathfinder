# Lancio non presidiato (Utilita' di pianificazione): preparation e poi ingestion di tutte le alberature, senza
# attese da tastiera. Cartelle e file in un JSON locale non versionato (vedi scheduled.sample.json e il README).
#
# Tutte le alberature si montano nello stesso container, sotto /app/input/<mount>, con una sola cartella di output:
# lo stato e' unico, quindi una foto presente in piu' alberature riceve l'unione dei loro album.
# <mount> deve essere di 4 cifre (es. 0001): e' un formato gia' escluso dagli album, quindi il nome della radice non
# diventa un album. Finisce nei path di state.jsonl: una volta scelto non va piu' cambiato.
#
# Exit code: 0 = passi riusciti (i file falliti restano nei log jsonl della cartella di output),
# 2 = configurazione non valida, altrimenti l'exit code del passo fallito.
param(
    [string]$ConfigFile = (Join-Path $PSScriptRoot 'scheduled.json'),
    [int]$Limit = 0,
    [switch]$RetryFailed
)
$ErrorActionPreference = 'Stop'
$LogRetentionDays = 60

# Il container scrive in UTF-8, ma Windows PowerShell 5.1 decodifica l'output dei comandi esterni con la codepage
# della console (OEM, es. 850): le lettere accentate uscirebbero storpiate a schermo e nel log.
try {
    [Console]::OutputEncoding = [System.Text.UTF8Encoding]::new($false)
} catch {
    # senza una console (alcuni lanci pianificati) la codifica non si puo' cambiare: si prosegue
}

function Read-Config([string]$path) {
    if (-not (Test-Path -LiteralPath $path)) { throw "File di configurazione mancante: $path" }
    $cfg = Get-Content -Raw -LiteralPath $path | ConvertFrom-Json
    foreach ($key in 'envFile', 'sshKey', 'outputDir', 'logDir', 'image', 'roots') {
        if (-not $cfg.$key) { throw "Configurazione: manca '$key'" }
    }
    foreach ($file in $cfg.envFile, $cfg.sshKey) {
        if (-not (Test-Path -LiteralPath $file -PathType Leaf)) { throw "File inesistente: $file" }
    }
    $mounts = @{}
    foreach ($root in @($cfg.roots)) {
        if ("$($root.mount)" -notmatch '^\d{4}$') {
            throw "Mount '$($root.mount)': servono 4 cifre (es. 0001), altrimenti il nome diventa un album"
        }
        if ($mounts.ContainsKey($root.mount)) { throw "Mount '$($root.mount)' usato due volte" }
        $mounts[$root.mount] = $true
        if (-not (Test-Path -LiteralPath $root.path -PathType Container)) { throw "Cartella inesistente: $($root.path)" }
    }
    return $cfg
}

# Esegue docker con l'output (anche stderr) sulla console e nel log; ritorna l'exit code
function Invoke-Docker([string[]]$arguments, [string]$log) {
    $previous = $ErrorActionPreference
    # con "Stop", Windows PowerShell 5.1 interromperebbe lo script alla prima riga su stderr
    $ErrorActionPreference = 'Continue'
    try {
        & docker @arguments 2>&1 | ForEach-Object { "$_" } | Tee-Object -FilePath $log -Append | Out-Host
        return $LASTEXITCODE
    } finally { $ErrorActionPreference = $previous }
}

try {
    $cfg = Read-Config $ConfigFile
} catch {
    Write-Host "Configurazione non valida: $($_.Exception.Message)" -ForegroundColor Red
    exit 2
}

New-Item -ItemType Directory -Force -Path $cfg.logDir, $cfg.outputDir | Out-Null
Get-ChildItem -LiteralPath $cfg.logDir -Filter '*.log' |
    Where-Object { $_.LastWriteTime -lt (Get-Date).AddDays(-$LogRetentionDays) } |
    Remove-Item -Force
$log = Join-Path $cfg.logDir ('ingestion-{0:yyyy-MM-dd_HHmmss}.log' -f (Get-Date))

$volumes = @()
foreach ($root in @($cfg.roots)) { $volumes += @('-v', "$($root.path):/app/input/$($root.mount):ro") }
$volumes += @('-v', "$($cfg.outputDir):/app/output", '-v', "$($cfg.sshKey):/app/.ssh/raspberrypi5:ro")

$exitCode = 0
foreach ($step in 'preparation', 'ingestion') {
    $options = @()
    if ($Limit -gt 0) { $options += @('--limit', "$Limit") }
    if ($RetryFailed -and $step -eq 'preparation') { $options += '--retry-failed' }
    # i media caricati non hanno piu' bisogno degli asset locali (v4/): si eliminano, i manifest restano
    if ($step -eq 'ingestion') { $options += '--prune-uploaded-assets' }
    $arguments = @('run', '--rm', '--env-file', $cfg.envFile) + $volumes + @($cfg.image, $step, '/app/input', '/app/output') + $options

    "=== $step $(Get-Date -Format o) ===" | Tee-Object -FilePath $log -Append | Out-Host
    $code = Invoke-Docker $arguments $log
    if ($code -ne 0) {
        # errore bloccante (config, lock, argomenti, Docker spento): inutile proseguire con il passo successivo
        "$step terminata con exit ${code}: mi fermo" | Tee-Object -FilePath $log -Append | Out-Host
        $exitCode = $code
        break
    }
}
"=== fine $(Get-Date -Format o), exit $exitCode ===" | Tee-Object -FilePath $log -Append | Out-Host
exit $exitCode
