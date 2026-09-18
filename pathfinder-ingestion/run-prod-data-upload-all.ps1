# Esegue il container Docker
docker run  `
    --rm `
    --env-file C:/a/projects/pathfinder/pathfinder-ingestion/.env.prod `
    -v "C:\a\tmp\pathfinder_data_prod:/app/output" `
    vitalegi/pathfinder-ingestion `
    data-ingestion.py `
    "/app/output"

Read-Host -Prompt "Premi INVIO per uscire..."