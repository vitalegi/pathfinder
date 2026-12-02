param(
    [Parameter(Mandatory=$true)][string]$baseDir,
    [string]$tag = "latest"
)

$ErrorActionPreference = "Stop"
. "$PSScriptRoot/_invoke-checked.ps1"

Invoke-Checked { docker buildx build --platform linux/amd64 -t "vitalegi/pathfinder-ingestion:${tag}" --push "$baseDir/pathfinder-ingestion" }

Write-Host "Immagine pubblicata: pathfinder-ingestion:${tag}"
