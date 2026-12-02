param(
    [Parameter(Mandatory=$true)][string]$baseDir,
    [Parameter(Mandatory=$true)][string]$version
)

$ErrorActionPreference = "Stop"
. "$PSScriptRoot/_invoke-checked.ps1"

Push-Location "$baseDir/pathfinder-be"
try {
    Invoke-Checked { mvn clean verify -DskipTests }
}
finally { Pop-Location }

Invoke-Checked { docker buildx build --platform linux/amd64,linux/arm64 -t "vitalegi/pathfinder-be:${version}" -t "vitalegi/pathfinder-be:latest" --push "$baseDir/pathfinder-be" -f "$baseDir/pathfinder-be/src/main/docker/Dockerfile.jvm" }

Write-Host "Immagini pubblicate: pathfinder-be:${version} (+ :latest)"
Write-Host "Aggiorna PATHFINDER_BE_IMAGE_TAG in deploy/env/prod.env sul Raspberry, poi lancia update-raspberry.sh"
