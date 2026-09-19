# Chiede il percorso sorgente all'utente
$sourcePath = Read-Host -Prompt "Inserisci il percorso della cartella sorgente (es. C:\a\projects\pathfinder\sample\test1)"

# Pulisce eventuali virgolette inserite dall'utente
$sourcePath = $sourcePath.Trim('"')

# Controlla se il percorso esiste
if (-not (Test-Path -Path $sourcePath)) {
    Write-Error "Il percorso specificato non esiste: $sourcePath"
    exit 1
}

# Esegue il container Docker
docker run `
    --rm `
    --env-file C:/a/projects/pathfinder/pathfinder-ingestion/.env.prod `
    -v "${sourcePath}:/app/input" `
    -v "C:\a\tmp\pathfinder_data_prod:/app/output" `
    vitalegi/pathfinder-ingestion `
    data-preparation.py `
    "/app/input" `
    "/app/output"

Read-Host -Prompt "Premi INVIO per uscire..."