# Compila il jar (con i test) e costruisce l'immagine Docker
Set-Location $PSScriptRoot
mvn -B clean package
if ($LASTEXITCODE -ne 0) { Write-Error "Build Maven fallita"; exit 1 }
docker build -t vitalegi/pathfinder-ingestion-java .
Read-Host -Prompt "Premi INVIO per uscire..."
