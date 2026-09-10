# README

## Run

### Ambiente locale

- Build locale
- containerizza solo DB ed S3
- lanci mvn quarkus:dev e pnpm dev a mano

```shell script
cd deploy
docker compose --env-file env/local.env --profile localstack --profile postgres up -d
```

### Ambiente dev

- Build locale
- tutto in container

```shell script
cd deploy
docker compose --env-file env/dev.env --profile localstack --profile postgres up -d --build
```

### Ambiente prod

- Immagini scaricate da repository
- tutto in container

```shell script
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
#    PATHFINDER_BE_IMAGE_TAG=0.0.3
#    PATHFINDER_FE_IMAGE_TAG=0.0.3
./deploy/scripts/update-raspberry.sh
```
