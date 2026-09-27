# Chiede il percorso sorgente all'utente
$sourcePath = Read-Host -Prompt "Inserisci il percorso della cartella sorgente (es. C:\a\projects\pathfinder\sample\test1)"

# Pulisce eventuali virgolette inserite dall'utente
$sourcePath = $sourcePath.Trim('"')

# Controlla se il percorso esiste
if (-not (Test-Path -Path $sourcePath)) {
    Write-Error "Il percorso specificato non esiste: $sourcePath"
    exit 1
}

docker pull vitalegi/pathfinder-ingestion:latest 

$tmpPath = "C:\a\tmp\pathfinder_data_prod"

For ($i=0; $i -le 10; $i++) {
    docker run `
        --rm `
        --env-file C:/a/projects/pathfinder/pathfinder-ingestion/.env.prod `
        -v "${sourcePath}:/app/input" `
        -v "${tmpPath}:/app/output" `
        vitalegi/pathfinder-ingestion `
        data-preparation.py /app/input /app/output --limit 1000

    docker run  `
        --rm `
        --env-file C:/a/projects/pathfinder/pathfinder-ingestion/.env.prod `
        -v "${sourcePath}:/app/input" `
        -v "${tmpPath}:/app/output" `
        -v "C:/Users/Giorgio/.ssh/raspberrypi5:/app/.ssh/raspberrypi5:ro" `
        vitalegi/pathfinder-ingestion `
        data-ingestion.py /app/input /app/output
}

Read-Host -Prompt "Premi INVIO per uscire..."