param(
    [Parameter(Mandatory=$true)][string]$baseDir,
    [string]$tag = "latest"
)

$ErrorActionPreference = "Stop"

docker buildx build --platform linux/amd64 -t "vitalegi/pathfinder-ingestion:${tag}" --push "$baseDir/pathfinder-ingestion"

Write-Host "Immagine pubblicata: pathfinder-ingestion:${tag}"
