# Compila il jar (con i test) e costruisce l'immagine Docker
$ErrorActionPreference = "Stop"
. "$PSScriptRoot/../deploy/script/_invoke-checked.ps1"

Set-Location $PSScriptRoot
try {
    Invoke-Checked { mvn -B clean package }
    Invoke-Checked { docker build -t vitalegi/pathfinder-ingestion-java . }
    Write-Host "Immagine costruita: vitalegi/pathfinder-ingestion-java"
}
catch { Write-Host $_ -ForegroundColor Red }
Read-Host -Prompt "Premi INVIO per uscire..."
