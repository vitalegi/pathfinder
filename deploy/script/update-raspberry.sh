#!/bin/bash
set -e

docker compose --env-file prod.env -f docker-compose.prod.yml pull

docker compose --env-file prod.env -f docker-compose.prod.yml up -d

echo "Aggiornamento completato. Container attivi:"
docker compose --env-file prod.env -f docker-compose.prod.yml ps

echo
echo "Pulizia immagini non più referenziate:"
docker image prune -f
