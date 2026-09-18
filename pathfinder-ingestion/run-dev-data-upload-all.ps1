# Esegue il container Docker
docker run  `
    --rm `
    --env-file C:/a/projects/pathfinder/pathfinder-ingestion/.env.dev `
    -v "C:\a\tmp\pathfinder_data_dev:/app/output" `
    vitalegi/pathfinder-ingestion `
    data-ingestion.py `
    "/app/output"

Read-Host -Prompt "Premi INVIO per uscire..."