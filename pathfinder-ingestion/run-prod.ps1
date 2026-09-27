param(
    [string]$sourcePath
)

function Get-StringHash {
    param(
        [string]$InputString,
        [string]$Algorithm = "SHA256"
    )
    $bytes = [System.Text.Encoding]::UTF8.GetBytes($InputString)
    $stream = New-Object System.IO.MemoryStream(,$bytes)
    $hash = Get-FileHash -InputStream $stream -Algorithm $Algorithm
    return $hash.Hash
}

function Get-LastPathSegments {
    param(
        [string]$Path,
        [int]$Count = 3
    )
    $segments = $Path.Trim('\') -split '\\'
    $lastSegments = $segments[-$Count..-1]
    return ($lastSegments -join '_')
}

# Chiede il percorso sorgente all'utente
if (-not $sourcePath) {
    $sourcePath = Read-Host -Prompt "Inserisci il percorso della cartella sorgente (es. C:\a\projects\pathfinder\sample\test1)"
}

# Pulisce eventuali virgolette inserite dall'utente
$sourcePath = $sourcePath.Trim('"')

# Controlla se il percorso esiste
if (-not (Test-Path -Path $sourcePath)) {
    Write-Error "Il percorso specificato non esiste: $sourcePath"
    exit 1
}

$leafName = Get-LastPathSegments -Path $sourcePath -Count 3
$shortHash = (Get-StringHash -InputString $sourcePath).Substring(0, 8)
$tmpPath = "C:\a\tmp\pathfinder_data_prod\${leafName}_${shortHash}"

Write-Host "Utilizzo la cartella d'appoggio $tmpPath"

docker pull vitalegi/pathfinder-ingestion:latest 

docker run `
    --rm `
    --env-file C:/a/projects/pathfinder/pathfinder-ingestion/.env.prod `
    -v "${sourcePath}:/app/input" `
    -v "${tmpPath}:/app/output" `
    vitalegi/pathfinder-ingestion `
    data-preparation.py /app/input /app/output #--limit 1000

docker run `
    --rm `
    --env-file C:/a/projects/pathfinder/pathfinder-ingestion/.env.prod `
    -v "${sourcePath}:/app/input" `
    -v "${tmpPath}:/app/output" `
    -v "C:/Users/Giorgio/.ssh/raspberrypi5:/app/.ssh/raspberrypi5:ro" `
    vitalegi/pathfinder-ingestion `
    data-ingestion.py /app/input /app/output #--limit 1000

Read-Host -Prompt "Premi INVIO per uscire..."