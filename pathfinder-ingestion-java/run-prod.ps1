param(
    [string]$sourcePath,
    [int]$limit = 0
)

# Il container scrive in UTF-8: senza questa riga la console di Windows usa la codepage OEM e le lettere accentate
# escono storpiate.
try {
    [Console]::OutputEncoding = [System.Text.UTF8Encoding]::new($false)
} catch {
    # senza una console la codifica non si puo' cambiare: si prosegue
}

function Get-StringHash {
    param([string]$InputString)
    $bytes = [System.Text.Encoding]::UTF8.GetBytes($InputString)
    $stream = New-Object System.IO.MemoryStream(,$bytes)
    return (Get-FileHash -InputStream $stream -Algorithm SHA256).Hash
}

function Get-LastPathSegments {
    param([string]$Path, [int]$Count = 3)
    $segments = $Path.Trim('\') -split '\\'
    return ($segments[-$Count..-1] -join '_')
}

if (-not $sourcePath) {
    $sourcePath = Read-Host -Prompt "Inserisci il percorso della cartella sorgente (es. C:\a\projects\pathfinder\sample\test1)"
}
$sourcePath = $sourcePath.Trim('"')
if (-not (Test-Path -Path $sourcePath)) {
    Write-Error "Il percorso specificato non esiste: $sourcePath"
    exit 1
}

$leafName = Get-LastPathSegments -Path $sourcePath -Count 3
$shortHash = (Get-StringHash -InputString $sourcePath).Substring(0, 8)
$tmpPath = "C:\a\tmp\pathfinder_data_prod\${leafName}_${shortHash}"
Write-Host "Utilizzo la cartella d'appoggio $tmpPath"

$extra = @()
if ($limit -gt 0) { $extra += @("--limit", "$limit") }

# La preparation carica subito ogni file preparato; l'ingestion poi ritenta i falliti e pulisce gli orfani.
foreach ($step in @("preparation", "ingestion")) {
    docker run `
        --rm `
        --env-file C:/a/projects/pathfinder/pathfinder-ingestion-java/.env.prod `
        -v "${sourcePath}:/app/input:ro" `
        -v "${tmpPath}:/app/output" `
        -v "C:/Users/Giorgio/.ssh/raspberrypi5:/app/.ssh/raspberrypi5:ro" `
        vitalegi/pathfinder-ingestion-java `
        $step /app/input /app/output @extra
    if ($LASTEXITCODE -ne 0) {
        # exit 1/2 = errore bloccante (config, lock, argomenti): inutile proseguire con il passo successivo
        Write-Host "$step terminata con errore (exit $LASTEXITCODE): mi fermo." -ForegroundColor Red
        break
    }
}

Read-Host -Prompt "Premi INVIO per uscire..."
