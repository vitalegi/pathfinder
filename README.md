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

Lo stack di produzione (compose, `update.sh`, `release.sh`, modello del `.env`) è versionato in
`vitalegi/platform-3` (privato), [`stacks/pathfinder`](https://github.com/vitalegi/platform-3/tree/main/stacks/pathfinder), copia della cartella dello stack sul
Raspberry.

## Release

Le immagini `pathfinder-be` e `pathfinder-fe` si costruiscono in GitHub Actions (`.github/workflows/release.yml`) e
sono pubblicate su GHCR (`ghcr.io/vitalegi/pathfinder-be` e `-fe`, solo `linux/arm64`). Non serve il PC: parte con un
tag `vX.Y.Z`; il tag lo crea lo script, che alza la versione di pom e package.json e crea la release su GitHub.

```powershell
.\deploy\script\bump-version.ps1 0.0.3            # dalla radice del repository
.\deploy\script\bump-version.ps1 0.0.3 -DryRun    # solo controlli e bump, poi annulla: non pubblica nulla
```

**Senza PC**: Actions → *Bump version* → Run workflow (anche dal telefono) su `main`: `bump` = `patch` (predefinito), `minor` o `major` calcola la versione dall'ultimo tag, oppure si scrive `X.Y.Z` in `version`. Fa le
stesse cose dello script (versione, elenco delle dipendenze, commit, tag, release GitHub); main ha un ruleset che richiede le PR: GitHub Actions deve poterlo aggirare (bypass) per il push del commit e avvia il workflow
Release sul tag. La logica è nel workflow condiviso `bump-version.yml` di `platform-3-workflows`.

Lo script è quello standard di tutte le applicazioni: controlla che il repository sia su `main`, pulito e allineato, e
che il tag sia libero; alza la versione di `pathfinder-be/pom.xml` e `pathfinder-fe/package.json` (l'ingestion Java ha
una versione sua); genera l'elenco delle dipendenze (`target/release/`, non committato); crea commit e tag annotato
`vX.Y.Z`, li pubblica e crea la release GitHub con le note generate e l'elenco in allegato.

I test girano solo sulle PR. Il workflow controlla che le modifiche dall'ultimo rilascio vengano da PR con la CI verde; se
non e' cosi' (per esempio un commit diretto su `main`) esegue i test di quel modulo, e se falliscono non pubblica. Poi costruisce con i Dockerfile
multi-stage (`pathfinder-be/Dockerfile`, `pathfinder-fe/Dockerfile`), scansiona l'immagine con Trivy (fallisce con
vulnerabilita' CRITICAL correggibili) e la pubblica con il tag `X.Y.Z`. Si puo' rilanciare da Actions → Release
scegliendo il tag. Ogni domenica `cleanup-images.yml` tiene le ultime 5 versioni di ogni immagine (il piano Free ha
500 MB di Packages).

L'ingestion (PC Windows) resta fuori dalla pipeline: l'immagine si costruisce sul PC con
`pathfinder-ingestion-java/build.ps1` (vedi il suo README).

In locale: `docker build -t pathfinder-be pathfinder-be`.

## Deploy

Sul Raspberry, come utente non root, dalla cartella dello stack:

```shell script
./release.sh 0.0.3   # aggiorna i tag nel .env e lancia update.sh
```

Il Raspberry scarica le immagini da GHCR (private). Una volta, come utente non root, con un token classic che ha solo lo
scope `read:packages`:

```shell script
echo "<token>" | docker login ghcr.io -u vitalegi --password-stdin
```
