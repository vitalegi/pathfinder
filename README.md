# README

## Run

### Ambiente locale

- Build locale
- containerizza solo il DB
- lanci mvn quarkus:dev e pnpm dev a mano

```shell script
cd deploy
docker compose --env-file env/local.env --profile postgres up -d
```

### Ambiente dev

- Build locale
- tutto in container

```shell script
cd deploy
docker compose --env-file env/dev.env --profile postgres up -d --build
```

### Ambiente prod

- Immagini scaricate da repository
- tutto in container

```shell script
cd deploy
docker compose --env-file env/prod.env -f docker-compose.yml -f docker-compose.prod.yml pull
docker compose --env-file env/prod.env -f docker-compose.yml -f docker-compose.prod.yml up -d
```

## Release

Le immagini `pathfinder-be` e `pathfinder-fe` si costruiscono in GitHub Actions (`.github/workflows/release.yml`) e
sono pubblicate su GHCR (`ghcr.io/vitalegi/pathfinder-be` e `-fe`, solo `linux/arm64`). Non serve il PC: parte con un
tag `vX.Y.Z`; il tag lo crea lo script, che alza la versione di pom e package.json e crea la release su GitHub.

```shell script
$version="0.0.3"
$baseDir = "C:/a/projects/pathfinder"
& "$baseDir/deploy/script/bump-version.ps1" -version $version -baseDir "$baseDir"
```

Il workflow esegue la CI di backend e frontend (se non e' verde non pubblica), costruisce con i Dockerfile
multi-stage (`pathfinder-be/Dockerfile`, `pathfinder-fe/Dockerfile`), scansiona l'immagine con Trivy (fallisce con
vulnerabilita' CRITICAL correggibili) e la pubblica con il tag `X.Y.Z`. Si puo' rilanciare da Actions → Release
scegliendo il tag. Ogni domenica `cleanup-images.yml` tiene le ultime 5 versioni di ogni immagine (il piano Free ha
500 MB di Packages).

L'ingestion (PC Windows) resta fuori dalla pipeline:

```shell script
& "$baseDir/deploy/script/build-and-push-ingestion.ps1" -version $version -baseDir "$baseDir"
```

In locale: `docker build -t pathfinder-be pathfinder-be` (il frontend richiede il secret `github_packages_token`,
vedi il Dockerfile).

## Deploy

```shell script
#update deploy/env/prod.env on target device, set updated image versions, e.g.:
#    PATHFINDER_BE_IMAGE_TAG=0.0.3
#    PATHFINDER_FE_IMAGE_TAG=0.0.3
./deploy/script/update-raspberry.sh
```

Il Raspberry scarica le immagini da GHCR (private). Una volta, come utente `pi`, con un token classic che ha solo lo
scope `read:packages`:

```shell script
echo "<token>" | docker login ghcr.io -u vitalegi --password-stdin
```
