param(
    [Parameter(Mandatory=$true)][string]$baseDir,
    [Parameter(Mandatory=$true)][string]$version
)

$ErrorActionPreference = "Stop"
. "$PSScriptRoot/_invoke-checked.ps1"

# Il token di GitHub Packages (pacchetti @vitalegi) entra nella build come secret di BuildKit
if (-not $env:GITHUB_PACKAGES_TOKEN) { throw "Variabile GITHUB_PACKAGES_TOKEN non impostata (token classic con read:packages)" }

Invoke-Checked { docker buildx build --platform linux/amd64,linux/arm64 --secret id=github_packages_token,env=GITHUB_PACKAGES_TOKEN -t "vitalegi/pathfinder-fe:${version}" -t "vitalegi/pathfinder-fe:latest" --push "$baseDir/pathfinder-fe" }

Write-Host "Immagini pubblicate: pathfinder-fe:${version} (+ :latest)"
Write-Host "Aggiorna PATHFINDER_FE_IMAGE_TAG in deploy/env/prod.env sul Raspberry, poi lancia update-raspberry.sh"
