# README

## Run

### Ambiente locale

```shell script
# locale (solo db+s3 in Docker, be/fe nativi)
cd deploy
docker compose --env-file env/local.env --profile localstack up -d
```

### Ambiente dev

```shell script
# dev (tutto containerizzato, build locale — override.yml si carica automaticamente)
cd deploy
docker compose --env-file env/dev.env --profile localstack up -d --build
```

### Ambiente prod

```shell script
# prod (Raspberry, immagini da DockerHub, MAI il profile localstack)
cd deploy
docker compose --env-file env/prod.env -f docker-compose.yml -f docker-compose.prod.yml pull
docker compose --env-file env/prod.env -f docker-compose.yml -f docker-compose.prod.yml up -d
```

## Package

```shell script
$version="0.0.3"
$baseDir = "C:/a/projects/pathfinder"
& "$baseDir/deploy/script/bump-version.ps1" -version $version -baseDir "$baseDir"
& "$baseDir/deploy/script/build-and-push-frontend.ps1" -version $version -baseDir "$baseDir"
& "$baseDir/deploy/script/build-and-push-backend.ps1" -version $version -baseDir "$baseDir"
& "$baseDir/deploy/script/build-and-push-ingestion.ps1" -version $version -baseDir "$baseDir"
```

## Deploy

```shell script
#update deploy/env/prod.env on target device, set updated image versions, e.g.:
#    BACKEND_IMAGE_TAG=0.0.3
#    FRONTEND_IMAGE_TAG=0.0.3
./deploy/scripts/update-raspberry.sh
```
