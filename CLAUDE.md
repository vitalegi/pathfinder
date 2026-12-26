# Pathfinder — contesto di progetto

> Documento di passaggio di consegne per Claude Code. Raccoglie decisioni, architettura e stato del progetto discussi finora.
> Dove una decisione è stata superata, vale l'ultima; le versioni precedenti sono indicate come **[superato]**.
> I punti marcati **[da verificare]** sono in conflitto o non confermati: controllare il codice prima di agire.
> Verifica sul codice fatta il 2026-11-25 (v0.0.17): i punti verificati sono marcati **[verificato]**.

<!-- standard:inizio — copia di platform-3/docs/claude-md-standard.md: modificare lì, non qui -->
## Regole comuni

**Richieste**
- Richieste non chiare: **fermarsi e chiedere prima di lavorare**, con una domanda breve e le opzioni, anche se una
  lettura sembra la più probabile. Sui dettagli con una scelta ovvia si procede e si dice quale scelta è stata fatta.
  Le attività automatiche (es. l'aggiornamento delle librerie) non hanno nessuno a cui chiedere: scelgono l'opzione
  più prudente e la segnalano nel riepilogo.

**Git**
- Prima di staccare un branch: `git fetch` e allineare a `origin/main`. Un branch già mergiato non si riusa: si riparte da `main`.
- Prima di aprire una PR: `git fetch` e controllare di essere allineati a `origin/main` (rebase o merge), poi rilanciare i controlli.
- Preferire **un solo argomento per PR**; la PR segue il template del repository. Il merge lo fa il proprietario.
- Messaggi di commit in inglese.

**Test**
- **TDD**: prima il test che fallisce, poi il codice.
- Un test verifica un **effetto** del codice (risposta, stato del database, calcolo, chiamata con parametri calcolati,
  gestione di un errore), con asserzioni sensate; mai solo i dati preparati dal test, mai scritto per alzare la coverage.
  Ogni test ha almeno un'asserzione.
- Mai saltare, disabilitare o mettere in quarantena un test per avere la CI verde: si corregge il test o il codice.
- Prima di ogni commit si eseguono i controlli locali del repository (comandi in questo file).

**Dipendenze, documentazione, segreti**
- Nuove librerie o estensioni: **chiedere prima** (licenza MIT o Apache-2.0, nessuna chiave di licenza).
- La documentazione di una funzionalità va nello stesso commit.
- Mai segreti nei file. Nei repository pubblici nessuna informazione sull'infrastruttura (host, domini, ID, percorsi).
- Date in UTC; gli orari dati al proprietario sono in Europe/Rome (con CET/CEST).
<!-- standard:fine -->

## 1. Cos'è

Pathfinder è una PWA personale di galleria foto/video (circa 66k file, ~400 GB di originali raccolti in 6 anni).
Per ora gli utenti sono 2 e vedono tutto. OneDrive è la *source of truth*: gli originali restano lì e l'app serve solo versioni ridotte e convertite.

- Dominio prod: `https://pathfinder.go-pucci.com` (il `www.` non è usato), API su `https://pathfinder.go-pucci.com/api`
- Repository GitHub: monorepo `vitalegi/pathfinder` con `pathfinder-be/`, `pathfinder-fe/`, `pathfinder-ingestion-java/`, `deploy/` (compose, env sample, script di build/deploy), `docs/`
- Immagini su GHCR (private, `linux/arm64`): `ghcr.io/vitalegi/pathfinder-fe`, `ghcr.io/vitalegi/pathfinder-be` [superato] Docker Hub
- Backend Maven: `it.vitalegi.pathfinder:pathfinder-be`

## 2. Architettura

> Architettura comune, convenzioni degli stack Docker, rilascio e autenticazione di tutte le app sono in
> `vitalegi/platform-3` (privato): [`architecture.md`](https://github.com/vitalegi/platform-3/blob/main/docs/architecture.md), [`stack.md`](https://github.com/vitalegi/platform-3/blob/main/docs/stack.md). Qui solo
> quanto è specifico di pathfinder o dell'host.

```
Internet → Cloudflare Tunnel (cloudflared) → Caddy (container "caddy", :8080)
                                              ├─ /      → pathfinder-fe (nginx unprivileged, statici Vue)
                                              └─ /api   → pathfinder-be (Quarkus) → Postgres (backend-net)
Media: SSD sul Raspberry, serviti da nginx con URL firmati (secure_link)
Ingestion: PC Windows separato → POST /internal/ingest
```

- **Host**: Raspberry Pi con Docker, sistema installato su SSD Samsung T5 500 GB (la SD resta come fallback). Utente `pi`.
- **Stack**: tutto in `/opt/stacks/pathfinder`; Caddy fa da reverse proxy per fe/be in uno stack dedicato, raggiungibile da cloudflared. Caddy rimuove il prefisso `/api` prima di girare la richiesta al backend (il backend espone ad es. `/media/...`). Fa eccezione `/api/auth/*`, che va senza togliere il prefisso al servizio condiviso `auth` (piattaforma: `stacks/caddy`).
- **cloudflared**: `/opt/stacks/cloudflared` (config.yml + credenziali montati read-only), stesso tunnel di mangar. Ingress `pathfinder.go-pucci.com` e `www.pathfinder.go-pucci.com` → `http://caddy:8080`. Immagine `dhi.io/cloudflared:2026-alpine`. Gli stack dell'host (`/opt/stacks`: cloudflared, caddy, postgres, pathfinder, ...) sono versionati in [`platform-3/stacks`](https://github.com/vitalegi/platform-3/tree/main/stacks), con segnaposto al posto di ID, domini e credenziali.
- **Postgres 18**: stack indipendente, rete `backend-net` (internal), porta 5432 solo su 127.0.0.1. Ha già backup/restore con dump `pg_dump` alle 2:00, upload su S3 con un'utenza dedicata. Compose e `dump-dbs.sh` in platform-3 `stacks/postgres`.
- **Storage media**: **migrato da S3 a storage locale** (SSD) con URL firmati via nginx `secure_link`. Funziona e le prestazioni sono ottime.
  - [superato] Bucket S3 `pathfinder-media-prod-590183794023-eu-south-1-an` / `pathfinder-media-dev-590183794023-eu-south-1-an` (eu-south-1), presigned URL a 72h.
  - S3 è stato rimosso completamente (codice, variabili `S3_*`/`AWS_*`, LocalStack, domini S3 nel CSP). Non reintrodurlo.
  - Il media server è il servizio `pathfinder-media` (`nginx/nginx-unprivileged:1.31-alpine`) in `deploy/docker-compose.yml`, config in `deploy/pathfinder-media/`. La firma è in `SecureLinkService`.
  - **URL stabili e cache (2026-12-15)**: la scadenza del link non dipende dall'istante della richiesta ma dalla finestra di 15 giorni in cui cade (arrotondamento per difetto, finestre sfasate per path con `hashCode`): per 15 giorni lo stesso asset ha lo stesso URL, quindi browser e Cloudflare lo tengono in cache. Ogni link scade 30 giorni dopo l'inizio della sua finestra (validità residua tra 15 e 30 giorni). Il media server risponde con `Cache-Control: public, max-age=1296000` (15 giorni) solo sulle risposte riuscite. Niente stato né Redis: la firma è deterministica. Il tempo arriva da un `Clock` iniettato (`ClockProducer`). [superato] scadenza `now + 365 giorni`, un URL nuovo a ogni richiesta; piano con Redis.
  - Niente versioning/retention sullo storage (l'originale è su OneDrive e il soft-delete dà già una finestra di recupero).

### Convenzioni degli stack Docker
Quelle comuni (no-new-privileges, `cap_drop: ALL`, non-root, `read_only`, reti, limiti, healthcheck, log rotation) sono
in [platform-3](https://github.com/vitalegi/platform-3/blob/main/docs/architecture.md#convenzioni-degli-stack-docker). Specifico di pathfinder:
- Tag immagini da env: `PATHFINDER_FE_IMAGE_TAG`, `PATHFINDER_BE_IMAGE_TAG`.
- `.env` con permessi 600 e backup cifrato fuori dal Raspberry (fatto).

### Operatività sul Raspberry (già attivi)
- Cron settimanale `docker system prune` + alert sulla soglia del disco
- Trivy: `/home/pi/scan-images.sh` il lunedì alle 7, report su Discord
- Metriche Docker raccolte ogni minuto, grafici `plot-*.sh` (gnuplot) ogni 30 minuti; la mappa dei colori sta in un file separato così che a parità di label il colore sia lo stesso
- CI/CD: le immagini si costruiscono in GitHub Actions, il deploy resta un pull manuale sul Raspberry (`/opt/stacks/pathfinder/release.sh X.Y.Z`, come `pi`, senza root né accessi dalla CI al Pi; versionato in platform-3 `stacks/pathfinder`). [superato] `deploy/docker-compose.prod.yml` e `deploy/script/update-raspberry.sh` nel repository.
  - Processo standard descritto in [platform-3](https://github.com/vitalegi/platform-3/blob/main/docs/architecture.md#rilascio). In pathfinder: `release.yml` parte con un tag `vX.Y.Z` (lo crea `bump-version.ps1`) o a mano da Actions: CI backend (`pathfinder-be-ci.yml`) e frontend (`pathfinder-fe-ci.yml`), poi il workflow condiviso `vitalegi/platform-3-workflows/.github/workflows/build-image.yml@main` (repository pubblico; niente copia locale: le modifiche si fanno lì).
  - **Maven Central e 429**: la CI del backend usa `actions/cache` su `~/.m2` con chiave di ripiego e `pathfinder-be/scripts/mvn-retry.sh` (ripete `mvn` solo se il fallimento è un download rifiutato; lo stesso script è nel Dockerfile). Test dello script: `pathfinder-be/scripts/test-mvn-retry.sh` (gira in CI).
  - `build-images-check.yml` costruisce le immagini senza pubblicarle sulle PR che toccano i Dockerfile; `cleanup-images.yml` tiene le ultime 5 versioni (piano Free: 500 MB di Packages, 2.000 minuti di Actions al mese: i workflow usano `concurrency` e filtri sui percorsi).
  - Sul Raspberry serve un `docker login ghcr.io` con un token classic `read:packages` (vedi README).
  - [superato] build e push dal PC con `build-and-push-frontend.ps1` e `build-and-push-backend.ps1` (rimossi).
  - Gli script PowerShell (`deploy/script/`, `pathfinder-ingestion-java/`) eseguono i comandi esterni con `Invoke-Checked` (`deploy/script/_invoke-checked.ps1`): `$ErrorActionPreference = "Stop"` da solo non ferma lo script se `docker`, `mvn`, `pnpm`, `git` o `gh` falliscono. Stesso schema di spesucce.
  - Il frontend si costruisce in Docker: il token di GitHub Packages entra come secret di BuildKit `github_packages_token` (`required=true`; in CI e' il `GITHUB_TOKEN` della workflow), usato solo durante `pnpm install` e mai salvato nei layer.

## 3. Backend — `pathfinder-be`

- **Quarkus 4.0.1** (JVM, niente native/GraalVM), Java 21, Lombok. Versione progetto 0.1.0.
- **Persistenza**: niente JPA, **MyBatis** con `quarkus-mybatis` 3.0.0 (2026-12-02; [superato] jOOQ 3.21.9 con codegen da Testcontainers).
  - I mapper sono in `mapper/` (`@Mapper`). Le query statiche stanno in annotazione (`@Select`/`@Insert`/`@Update`/`@Delete`, text block per quelle lunghe). Solo il SQL dinamico (`<if>`, `<foreach>`, `<choose>`) va in XML, in `src/main/resources/it/vitalegi/pathfinder/mapper/<Nome>Mapper.xml`, ad esempio la search e le query su liste di id.
  - I repository in `repository/` sono facciate sui mapper: tornano `Optional`, saltano la query con liste vuote e raggruppano i risultati.
  - Mappatura: `map-underscore-to-camel-case` e `arg-name-based-constructor-auto-mapping` costruiscono i record abbinando le colonne ai nomi dei parametri, che sono disponibili perché il pom compila con `-parameters`. Ogni parametro del costruttore deve avere una colonna: per esempio `NULL AS url` per `MediaAssetDto`.
  - `UuidTypeHandler` (`@MappedTypes`, registrato in automatico) serve perché MyBatis 3.5 non gestisce gli UUID. Gli `Instant` usano l'handler incluso in MyBatis.
  - ⚠️ Nell'XML `#{lista.size}` non funziona (MyBatis non legge proprietà dalle collezioni): si usa `<bind name="n" value="lista.size()"/>`.
- Migrazioni Flyway in `src/main/resources/db/migration` (`migrate-at-start`), ultima `V0.0.12__media-gps-index.sql`.
- **Dockerfile**: `pathfinder-be/Dockerfile`, multi-stage. Lo stage di build (`maven:3.10.3-eclipse-temurin-21`, stessa versione del wrapper: aggiornarle insieme) gira su `--platform=$BUILDPLATFORM` e fa `mvn package -DskipTests` (i test sono nella CI); lo stage runtime e' `eclipse-temurin:21-jre-alpine`, utente non-root `app`, `java -jar quarkus-run.jar`, `HEALTHCHECK` con il wget di busybox su `/q/health/live`. Il wrapper `mvnw` non si usa nell'immagine: senza `unzip` scarica il tar.gz e il controllo SHA (calcolato sullo zip) fallisce. Rimossi `quarkus-container-image-docker` e `src/main/docker`.
- **Variabili d'ambiente** (da `application.properties`): datasource Quarkus, `CORS_ORIGINS`, `QUARKUS_OIDC_AUTH_SERVER_URL` e `QUARKUS_OIDC_CLIENT_ID` (il backend valida solo l'access token: `application-type=service`, claim `token_use=access` e `client_id`), `INGEST_API_KEY`, `MEDIA_SECURE_LINK_SECRET`, `MEDIA_SECURE_LINK_BASEURL`, `MEDIA_LOCAL_DIR`, `MEDIA_DOWNLOAD_LINK_SECRET` (TTL dei link di download: 120 s).

### Modello dati (stato attuale dopo V0.0.11)
- **media**: `media_id`, `filename`, `kind` (image/video), coordinate GPS + `gps_altitude`, `width`, `height`, `size_bytes`, `duration_milliseconds`, `content_type`, `taken_at`, `create_date`, `last_updated`, `sha256` (UNIQUE), `pipeline_version`, `deleted_at` (valorizzato per i media nel Cestino), `taken_at_edited` e `gps_edited` (data o posizione cambiate a mano: l'ingestion non le riscrive), `interesting_at` (V0.0.10: media segnato "interessante" per i social, indice parziale)
- **purged_media**: `sha256` (PK), `purged_at`: contenuti eliminati definitivamente, che l'ingestion non deve rimettere in galleria.
- **social_post** (V0.0.11, issue #76): `post_id`, `title`, `caption`, `publish_date` (giorno, previsto o effettivo), `status` (`DRAFT`/`READY`/`PUBLISHED`), `create_date`, `last_updated`. **social_post_media**: `post_id`, `media_id`, `position` (PK su post e media, FK in cascata: un media eliminato definitivamente esce dal post). **social_post_tag**: `post_id`, `tag_id`, `value`.
- **media_asset**: `media_asset_id`, `media_id`, `asset_kind` (`THUMB_SMALL`/`THUMB_LARGE`/`PREVIEW`/`ORIGINAL`), `width`, `height`, `size_bytes`, `content_type`, `storage_path`. La durata sta solo su media.
- **tag**: `tag_id`, `source` (`FILE_METADATA`/`FOLDER_PATH`/`USER`), `namespace`, `name`, con UNIQUE(source, namespace, name)
- **media_tag_value**: `media_tag_id`, `media_id`, `tag_id`, `entry_source` (`AUTOMATIC`/`USER_INPUT`), `value`, con UNIQUE(media_id, tag_id, value)
  - Più valori per la stessa coppia media/tag sono ammessi (più località, più persone).
  - Tag "solo etichetta": `value` non è nullable ed è uguale al name o a un valore fisso.
- **media_tag_value_removed**: `media_id`, `tag_id`, `value` (PK sui tre, FK in cascata): valori `AUTOMATIC` tolti a mano, che l'ingestion non deve rimettere.
- **pic_of_the_day** (V0.0.9, issue #70): `day` (PK, giorno Europe/Rome), `media_id` (FK, `ON DELETE CASCADE`), `create_date`: un media al giorno, storico di 365 giorni (`PicOfTheDayRepository.HISTORY_DAYS`). La migrazione ha eliminato lo storico precedente. [superato] `pics_of_the_day` con 12 media al giorno e 30 giorni di storico (V0.0.6); prima ancora `pic_of_the_day` della V0.0.5.
- Path degli asset costante per media (hash sha256 + estensione, es. `/preview/{hash}.jpg`), mentre cambiano solo i parametri di firma: il path si può usare come chiave di cache.
- In futuro: associare media e tag a utenti/gruppi per definire coni di visibilità.

### API
- `POST /media/search` (`@Authenticated`): paginazione **a cursore** (`cursor`, `sortDir`, `pageSize`) [superata la paginazione a offset]. Filtri: `tagFilters`, `type`, `takenAfter`/`takenBefore`, dimensioni, gps. `sortDir` ordina per `takenAt`.
  - Risposta `PageResponse<T>` = record `(items: List<T>, cursor: String)` (il campo si chiama `cursor`, non `nextCursor`).
  - Gli item sono `MediaSummaryDto` con una lista di `MediaAssetDto`, ciascuno con l'URL firmato già pronto per tutti i formati.
  - Ogni item ha anche `tags: [{tagId, value}]` in forma compatta: namespace e name si ricavano dal `tagId` con lo store `tags.ts` (da `GET /tags`). Misurato il 2026-11-27 su 66k media / 944k valori: +0,6–2,2 ms a pagina da 60 e circa +3 KB gzip. Non usare il formato `MediaTagDto`, che raddoppia la risposta.
  - `takenMonth` + `takenDay` (insieme, oppure nessuno dei due; altrimenti 400): media scattati in quel giorno/mese di qualsiasi anno, calcolato in Europe/Rome (`taken_at AT TIME ZONE 'Europe/Rome'`). Usato da "Accadde oggi".
- `GET /media/pic-of-the-day` (`VIEW_MEDIA`, issue #70): lo storico della "Pic of the day", `List<PicOfTheDayDto>` = `{day, media: MediaSummaryDto}` dal giorno più recente, ultimi 365 giorni, lista vuota se non ci sono media. Il media di oggi si sceglie a caso alla prima richiesta del giorno (Europe/Rome, `AppZone.ROME`), uguale per tutti gli utenti, evitando quelli usciti nell'ultimo anno (se non ne restano, uno qualsiasi). Dal 2026-12-23 (`PicOfTheDayService.FIRST_DAY`) ogni giorno ha il suo media: i giorni in cui nessuno ha aperto la sezione si scelgono alla prima richiesta seguente, dal più vecchio (non prima di quella data né oltre lo storico); un giorno passato con il media nel Cestino non si riempie di nuovo (con l'eliminazione definitiva la riga sparisce e il giorno si riempie alla richiesta seguente). Nessuno scheduler; le richieste concorrenti si serializzano con `LOCK TABLE pic_of_the_day IN SHARE ROW EXCLUSIVE MODE` e rilettura (`PicOfTheDayService`). I giorni con il media nel Cestino non si mostrano; se ci finisce quello di oggi, alla richiesta seguente se ne sceglie un altro. [superato] `GET /media/pics-of-the-day` con 12 media al giorno.
- **Mappa (issue #67)**, permesso `VIEW_MEDIA`: `POST /media/map` con i filtri della galleria (`tagFilters`, `kinds`, `takenAfter`/`takenBefore`, `interesting`, `post`), l'area visibile (`minLat`/`maxLat`/`minLon`/`maxLon`, obbligatoria, senza attraversare l'antimeridiano) e lo `zoom` di MapLibre (0-22). Risponde con al massimo 50 `MediaClusterDto` (`latitude`/`longitude` = media delle coordinate, `count`, rettangolo `minLat`…`maxLon` con tutti i media del gruppo, `cover` = il media più recente solo per i gruppi fino a 50 media), dal più numeroso (`MediaMapService`). Raggruppamento: griglia quadrata sulla proiezione di Mercatore con celle di circa 64 px allo zoom richiesto (SQL `mapCells`, filtri condivisi con la ricerca nel frammento `<sql id="filters">`); se le celle sono più di 50 si uniscono a quattro a quattro finché non bastano, così nessun media resta fuori. Limite noto: una zona a cavallo di due celle mostra due gruppi vicini. Indice parziale `media_gps_idx` (V0.0.12).
- **Mi sento fortunato (issue #61)**, permesso `VIEW_MEDIA`: `GET /media/random` risponde con un media a caso fuori dal Cestino (`MediaSummaryDto`, 204 se non ce ne sono). Gli id dei media sono UUID casuali, quindi si parte da un UUID casuale e si prende il primo media con id maggiore o uguale (ripartendo dal primo dopo l'ultimo): una sola lettura dell'indice della chiave primaria invece di `ORDER BY random()` su 66k righe (`MediaService.random`). `GET /media/{mediaId}` risponde con un media (404 se non esiste o è nel Cestino), per riaprire il link di un media.
- `GET /tags`: namespace → tag → valori distinti, per il pannello dei filtri. Niente `mediaCount`; i tag "solo etichetta" sono una singola entry in `values`.
- **Permessi (RBAC, issue #58, 2026-12-19)**: i gruppi Cognito (`cognito:groups`) diventano ruoli; `PATHFINDER_ADMIN` ha tutti i permessi, `PATHFINDER_USER` ha `VIEW_MEDIA` e `DOWNLOAD_MEDIA`, chiunque altro nessuno (403 ovunque, non vede i media). Enum `Permission` (`VIEW_MEDIA`, `DOWNLOAD_MEDIA`, `EDIT_MEDIA`, `DELETE_MEDIA`, `MANAGE_SOCIAL`), gruppi in `pathfinder.rbac.<GRUPPO>` (`RbacConfig`), controllo con `Authorization.require` nelle resource. `GET /session` (`@Authenticated`) risponde con `sub` e permessi. Dettagli ed elenco degli endpoint per permesso in [`docs/access-control.md`](docs/access-control.md). Nei test `@TestSecurity(roles = ...)` va sui singoli metodi: sulle classi `@Nested` non viene applicata (401).
- **Modifica dei metadati (issue #60, 2026-12-21)**, permesso `EDIT_MEDIA`: `PUT /media/{mediaId}/metadata` con `{takenAt, gps: {latitude, longitude, altitude} | null, tags: [{tagId | namespace+name, value}]}`, risponde con il `MediaSummaryDto` aggiornato (`MediaMetadataService`). `takenAt` è obbligatoria; `tags` sostituisce tutti i valori tranne gli EXIF (che non si toccano); un tag nuovo si crea con source `USER`. 404 per un media assente o nel Cestino.
  - **Vince la modifica**: data e posizione cambiate a mano hanno il flag `*_edited` e l'ingestion non le sovrascrive; un valore `AUTOMATIC` tolto finisce in `media_tag_value_removed` e l'ingestion non lo rimette (si sblocca se l'utente lo aggiunge di nuovo); i valori aggiunti sono `USER_INPUT`.
- **Cestino (issue #59, 2026-12-21)**, permesso `DELETE_MEDIA` (solo admin): `POST /media/delete`, `/media/restore`, `/media/purge` (body: lista di id, 204; lista vuota 400) e `GET /media/trash?cursor&pageSize` (`PageResponse<MediaSummaryDto>` con `deletedAt`, dall'ultimo eliminato, cursore su `deleted_at`). `MediaTrashService`.
  - Soft-delete: il media resta in `media` con `deleted_at` e sparisce da ricerca (quindi anche "Accadde oggi"), "Pic of the day", tag dei filtri e download (`findByMediaIds` esclude i media nel Cestino). Eliminarlo di nuovo non cambia la data.
  - Eliminazione definitiva dopo 30 giorni (`MediaTrashService.RETENTION`) o subito con `purge`: righe (asset, tag e pic of the day in cascata), poi i file degli asset non più usati da altri asset (`MediaFileStore`, solo dentro `media.local.dir`), e lo sha256 in `purged_media`. Nessuno scheduler: i media scaduti si eliminano all'avvio e a ogni apertura del Cestino.
  - ⚠️ Il backend deve poter **scrivere** nella cartella dei media (`MEDIA_LOCAL_DIR`) per cancellare i file: va montata in lettura/scrittura nello stack di prod.
  - Ingestion: un media nel Cestino resta nel Cestino anche se il manifest arriva di nuovo; uno sha256 in `purged_media` viene ignorato e i file appena caricati per lui si cancellano se nessun asset li usa.
- **Social, "Interessante" (issue #76, parte 1, 2026-12-23)**, permesso `MANAGE_SOCIAL` (solo admin): `POST /media/interesting/add` e `/media/interesting/remove` (body: lista di id, 204; lista vuota 400) segnano o tolgono il segno, uguale per tutti gli utenti (`MediaInterestingService`); segnare di nuovo non cambia la data. `MediaSummaryDto.interesting` e il filtro `interesting: true` di `POST /media/search`. Un media nel Cestino tiene il segno e lo ritrova al ripristino.
- **Social, post (issue #76, parte 2)**, permesso `MANAGE_SOCIAL`: `GET /social/posts` (`SocialPostSummaryDto`: titolo, stato, data, numero di media e copertina, dall'ultimo modificato), `POST /social/posts` `{title?, mediaIds}` (bozza; tag = coppie tag/valore comuni a tutti i media, esclusi gli EXIF; senza titolo l'album comune, altrimenti "Nuovo post"), `GET/PUT/DELETE /social/posts/{postId}` (`SocialPostDto` con i media in ordine; il `PUT` sostituisce titolo, didascalia, data, stato, tag e ordine) e `POST /social/posts/{postId}/media` (aggiunge in fondo i media mancanti). `SocialPostService`.
  - Cestino: un media nel Cestino resta nel post ma non si vede (né nel dettaglio né nel conteggio); il `PUT` lo rimette nella sua posizione, così al ripristino torna dov'era. Eliminato definitivamente esce dal post; un post rimasto vuoto resta.
  - `MediaSummaryDto.posts`: post in cui compare il media (`{postId, title, status, publishDate}`, dal più recente), letti per pagina come i tag. Filtro `post` di `POST /media/search`: `IN_POST`, `PUBLISHED`, `NEVER_PUBLISHED`.
- Login, refresh, logout e `me` **non sono più nel backend**: sono del servizio condiviso `auth` (`/api/auth/{config,callback,refresh,logout,me}`; refresh token in cookie `HttpOnly; Secure; SameSite=Strict`).
- `POST /internal/ingest`: token statico (`INGEST_API_KEY`) + regola Cloudflare Access dedicata.
- Download: `POST /media/download/link` firma il link (TTL 120 s), `GET /media/download` risponde con lo zip degli `ORIGINAL` se i media sono più di uno, con il file così com'è se è uno solo (nome del sorgente con l'estensione del file convertito, `IMG_1.HEIC` → `IMG_1.jpg`; `MediaDownloadService.singleFile`, 2026-12-17). Download/share multipli: il backend genera uno zip in modo **asincrono**. Anche lo share di un singolo file passa dal backend, perché l'app mostra versioni ridotte.

## 4. Autenticazione — AWS Cognito

- Flusso standard (Hosted UI, Authorization Code + PKCE, servizio condiviso `auth`) in [platform-3](https://github.com/vitalegi/platform-3/blob/main/docs/architecture.md#autenticazione). Il backend di pathfinder **valida** soltanto l'access token; login, refresh e logout sono del servizio `auth`. Il frontend legge dominio e client id da `GET /api/auth/config` all'avvio (`stores/authConfig.ts`, copia in localStorage per l'uso senza rete); in sviluppo valgono le variabili `VITE_COGNITO_*` di `.env.development` e il proxy Vite inoltra `/api/auth` a un `auth` locale (porta 8081, profilo per l'host `localhost`).
- **Verifica del nome dell'host nelle chiamate in uscita** (issue #16): il log "Default SSL endpoint verification has been disabled" viene da Quarkus (`NettyProcessor` imposta `io.netty.handler.ssl.defaultEndpointVerificationAlgorithm=NONE`, solo il default di Netty): il client delle chiavi OIDC controlla comunque l'host (TLS registry di Quarkus, algoritmo `HTTPS`). Lo prova `OidcHostnameVerificationTest`: un certificato fidato ma valido per un altro nome viene rifiutato. Il messaggio si puo' ignorare; non impostare la proprieta' a mano.
- **Gruppi** `PATHFINDER_ADMIN` e `PATHFINDER_USER`, da creare a mano in entrambi i pool; il gruppo entra nell'access token solo con un token nuovo (login o refresh). Vedi [`docs/access-control.md`](docs/access-control.md).
- Due User Pool separati, region eu-south-1:
  - **dev**: "Pathfinder - dev", pool `eu-south-1_UJh9T58Gg`, dominio `https://eu-south-1ujh9t58gg.auth.eu-south-1.amazoncognito.com`, client `4ctta3gqage1imq7b99s8eanr3`
  - **prod**: dominio `https://eu-south-120jenjaqa.auth.eu-south-1.amazoncognito.com`, client `1bfqvn6joq9rkab3hdl8vscnn1`, redirect `https://pathfinder.go-pucci.com/callback`
- App Client SPA senza client secret, scope `openid` + `email`.
- La registrazione self-service è disabilitata: gli account sono creati a mano.
- Al logout si invalida anche la sessione Hosted UI (redirect al logout endpoint di Cognito), non solo il cookie.
- **Fatto**: registrazione, login, logout, refresh e validazione a backend.
- **Prossimo**: social login (Meta, Google, Apple) come IdP federati dentro Cognito, con account linking automatico sulla stessa email, e registrazione con email.
- Futuro: migrare altri 3-4 applicativi a questo SSO (uno ha utenti esterni).

## 5. Frontend — `pathfinder-fe`

- Vue 3 + TypeScript + **Nuxt UI v4** (modalità Vue, plugin Vite, senza Nuxt) + **Tailwind v4**, vue-router, Pinia. **Niente axios**. Swiper per le gesture del viewer. Stack comune a tutti i frontend: [`platform-3/docs/frontend-stack.md`](https://github.com/vitalegi/platform-3/blob/main/docs/frontend-stack.md) (pathfinder-fe è stato il pilota, 2026-11-27; accorgimenti generali di Nuxt UI e Tailwind descritti lì); codice condiviso in `vitalegi/vue-kit`. [superato] PrimeVue 5 + primeicons.
  - Nuxt UI: tema `primary: emerald`, `neutral: slate` (stessi toni del vecchio Aura), `colorMode: true` (tema chiaro o scuro come il sistema: `useDark` di VueUse mette la classe `dark` su `<html>`; `public/color-mode.js`, caricato in `index.html` prima dell'app, la applica subito per evitare il lampo chiaro; [superato] `colorMode: false`, app sempre chiara), icone Lucide incluse nella build con `@iconify-json/lucide` + `icon.clientBundle.scan` (nessuna chiamata all'API Iconify: il CSP resta invariato). Componenti auto-importati (`components.d.ts`, `auto-imports.d.ts` generati e versionati).
  - ⚠️ Colori solo dal tema: variabili `--ui-*` di Nuxt UI (`--ui-bg`, `--ui-bg-muted`, `--ui-bg-elevated`, `--ui-text`, `--ui-text-muted`, `--ui-text-highlighted`, `--ui-border`, `--ui-primary`, ...), mai valori fissi, così i testi restano leggibili anche in dark. Anche il viewer segue il tema. Eccezioni: ombre e l'icona play sopra le miniature (bianca con ombra, perché sta sopra la foto).
  - ⚠️ `#app` in `index.html` deve avere `class="isolate"`: drawer e menu di Nuxt UI stanno in fondo al body con `z-index: auto` e senza il contesto isolato finiscono sotto la toolbar sticky.
  - ⚠️ Gli stili globali (`base.css`, `main.css`) stanno nel layer `base`: fuori dai layer sovrascriverebbero le utility di Nuxt UI (es. `* { font-weight: normal }`). Gli stili scoped dei componenti restano fuori dai layer e vincono sulle utility.
- **Cestino**: rotta `/trash/:mediaId?` (`GalleryView` `mode="trash"`, store `trash.ts`, riletto a ogni apertura), voce "Cestino" nel menu delle sezioni e `meta.permission: 'DELETE_MEDIA'` (senza il permesso si torna alla galleria). "Elimina" nel viewer e nella barra della selezione chiede conferma (`ConfirmDialog`), poi il media sparisce da tutte le sezioni caricate e il viewer passa al media accanto (`services/mediaTrash.ts`). Nel Cestino i pulsanti sono "Ripristina" (senza conferma) ed "Elimina definitivamente" (con conferma).
- **Social (issue #76, parte 1)**: con `MANAGE_SOCIAL` il viewer ha la stella tra i pulsanti in alto (piena se il media è "interessante"; non nel Cestino), la barra della selezione ha la stella (segna i selezionati, o toglie il segno se lo sono già tutti), le miniature dei media segnati hanno una stella bianca in basso a sinistra (`PhotoCell` legge il permesso dallo store), il pannello dei filtri ha "Solo interessanti" (query string `interesting=1`). Sezione "Social" (`/social/:mediaId?`, `GalleryView` `mode="social"`, store `social.ts`, titolo "Social"): i media segnati, dal più recente, con lo stesso pannello dei filtri della galleria tranne "Solo interessanti" (filtri propri in `social.ts`, riflessi nella query string come in galleria); togliendo il segno il media esce dalla lista e il viewer passa al media accanto. `services/mediaInteresting.ts` aggiorna tutte le sezioni caricate; la sezione si rilegge alla prossima apertura dopo un segno nuovo o un ripristino.
- **Social, post (issue #76, parte 2)**: schede "Interessanti" e "Post" (`SocialTabs`). "Post" (`/social/posts`, `SocialPostsView`, store `socialPosts.ts`): card con copertina 4:5, titolo, numero di media e data, raggruppate in Bozze, Da pubblicare, Pubblicati (`utils/socialPosts.ts`). Dettaglio (`/social/posts/:postId/:mediaId?`, `SocialPostView`): striscia dei media nel ritaglio scelto (4:5 o 1:1, solo vista, non salvato), frecce ◀ ▶ e trascinamento (drag and drop HTML) per l'ordine, × per togliere un media, tap per il viewer; titolo, didascalia, data, tag del post (togli o aggiungi dai tag dei media, esclusi gli EXIF); "Salva" e i pulsanti di stato ("Segna come da pubblicare", "Segna come pubblicato" mette la data di oggi se manca, "Torna in bozza", "Riporta da pubblicare"); "Elimina post" con conferma. Il "+" in fondo alla striscia salva, svuota la galleria e la apre con i tag del post (valori dello stesso tag in OR, tag diversi in AND) e `addTo=<postId>`. Dalla selezione (galleria e Interessanti) "Aggiungi a un post" apre `PostPicker`: "Nuovo post" (poi apre il dettaglio) o un post esistente (prima quello di `addTo`, poi bozze e da pubblicare, i pubblicati in fondo; con `addTo` si torna al post), con l'avviso se alcuni media sono già stati pubblicati. Badge sulle miniature accanto alla stella: "in un post" (carosello) per bozze e da pubblicare, "pubblicato" (aereo di carta) se almeno un post è pubblicato; nella sezione Social le miniature dei media già in un post sono attenuate (`PhotoCell` `dimUsed`), così risaltano quelli ancora da usare; storico "Pubblicato il … · titolo" nel pannello info del viewer (`MediaInfoDetails`); filtro "Post" (Tutti, In un post, Pubblicati, Mai pubblicati, query string `post`). `services/socialPosts.ts` aggiorna i post dei media in tutte le sezioni caricate.
- **Modifica dei metadati**: con `EDIT_MEDIA` il pannello info del viewer ("i") ha la matita accanto alla data, in `MediaInfoGlass` e `MediaInfoDetails` (prop `editable`; non nel Cestino; tolta dai pulsanti in alto per averne meno), che apre `MediaEditForm` (modale): data e ora di scatto (`datetime-local` letto come ora di Roma, `utils/romeDateTime.ts`), latitudine/longitudine (virgola o punto, "Rimuovi" toglie la posizione; l'altitudine resta solo se le coordinate non cambiano), album e altri tag con suggerimenti dai tag esistenti (`datalist`). Un tag scritto a mano riusa quello esistente con lo stesso namespace e name (`utils/metadataEdit.ts`). Dopo il salvataggio il media si aggiorna in tutte le sezioni caricate e i tag si rileggono (`services/mediaMetadata.ts`); l'ordine della griglia cambia solo quando si ricarica.
- **Permessi**: `stores/session.ts` legge `GET /api/session` (`can(permesso)`); una guard dopo `installAuthGuard` manda chi non ha `VIEW_MEDIA` su `/no-access` (`NoAccessView`: email, "Riprova" con token nuovo, "Esci"); senza `DOWNLOAD_MEDIA` spariscono i pulsanti "Scarica" (prop `canDownload` di `PhotoViewer` e `SelectionBar`).
- **Auth e API** da `@vitalegi/auth-cognito` e `@vitalegi/api-client` (repo `vitalegi/vue-kit`):
  - `stores/auth.ts`: `defineAuthStore<AuthUser>` (Hosted UI + PKCE, verifica dello `state` OAuth, token solo in memoria, refresh dal cookie httpOnly). Cognito rimanda a `/callback` del frontend, pagina d'appoggio che chiama `handleCallback(code, state)` e riapre la pagina restituita o la home `/`; se il login fallisce mostra l'errore e il pulsante "Riprova" (nuovo SSO).
  - `api.ts`: `createAuthenticatedApiClient` con `baseUrl: '/api'`; un solo refresh per più 401 contemporanei; se la sessione non è recuperabile pulisce lo store e torna sulla landing con l'avviso (`/?expired=1`). [superato] pagina `session-expired`. Si usa con `api.json<T>(path, { method, body })` (body serializzato in JSON).
  - `router/index.ts`: `installAuthGuard` ripristina la sessione al primo ingresso e protegge le rotte con `meta.requiresAuth`. In `main.ts` parte il refresh proattivo ogni 5 minuti.
  - `server.deps.inline` per `@vitalegi` in `vitest.config.ts` serve ancora: la 0.1.0 su GitHub Packages ha import interni senza estensione. La correzione è già nel kit (vue-kit `165b8e4`) e il workaround si toglie quando si installa una versione che la contiene.
- **Dev**: backend `http://localhost:8080`, frontend `http://localhost:5173`. Il proxy Vite gira `/api` al backend, così il frontend chiama sempre `/api` come in prod.
- **Container**: nginx unprivileged (`nginxinc/nginx-unprivileged`, con possibile passaggio a `nginx/nginx-unprivileged:1.31-alpine`).
  - ⚠️ L'header `Content-Security-Policy` in `nginx.conf` va scritto su **una sola riga fisica** (oppure con `set $csp` concatenati). Su più righe produceva un header invalido in produzione: bug già corretto.
  - Il CSP non contiene il dominio di produzione (2026-12-26): gli URL firmati dei media (`MEDIA_SECURE_LINK_BASEURL`) sono sulla stessa origine dell'app, coperta da `'self'` (il `www.` non è usato). Se i media passassero a un altro host, andrebbe aggiunto con un template riempito dall'ambiente, come in mangar, non scritto nel file.
- **PWA**: si chiama "Pathfinder", con prompt custom "Aggiungi a Home Screen".
  - Offline e mai autenticato: landing con il bottone di login disabilitato.
  - Offline e già autenticato: galleria con i media già in cache.

### Pagine e UX
- **Rotte (2026-12-14)**: `/` (`home`, `HomeView`) mostra la galleria con una sessione e la landing con il pulsante "Accedi" senza; `/gallery/:mediaId` (`gallery-media`) è il viewer della galleria; poi `/on-this-day/:mediaId?`, `/pic-of-the-day/:mediaId?` (il vecchio `/pics-of-the-day/:mediaId?` rimanda lì), `/lucky/:mediaId?`, `/map`, `/social/:mediaId?`, `/social/posts`, `/social/posts/:postId/:mediaId?`, `/trash/:mediaId?`, `/no-access` e `/callback`. Niente barra globale: ogni sezione ha la sua toolbar.
  - ⚠️ Non usare `/media/*` per le rotte dell'app: è il prefisso del media server (proxy Vite in sviluppo).
  - La guard (`installAuthGuard` con `redirectTo`) manda chi apre una pagina protetta senza sessione su `/?redirect=<path>`; la landing passa il path a `login({ redirectTo })`, così dopo il SSO si riapre quella pagina.
  - Nomi delle rotte di griglia e viewer per ogni sezione in `utils/galleryRoutes.ts`.
  - [superato] `/gallery/:mediaId?` come galleria, `/about`, `/session-expired` e la barra globale Home/Gallery/Esci.
- **Griglia**: celle quadrate, 3 colonne fisse su mobile; su schermi più grandi il numero di colonne varia con le celle fisse a 300 px. Icona play sulle preview dei video. Infinite scroll.
- **Asset per contesto**: `THUMB_SMALL` nella griglia (`THUMB_LARGE` quando le colonne diventeranno dinamiche), `PREVIEW` nel viewer (anche per i video), `ORIGINAL` solo su richiesta di qualità massima (funzionalità futura).
- **Pulsanti in alto nel viewer** (tutti tondi con lo sfondo `soft`): "i", poi fuori dalla selezione "Scarica" (l'`ORIGINAL` del media, senza zip) e in selezione il pallino con la posizione del media tra i selezionati, poi la chiusura.
- **Pannello info nel viewer**: pulsante "i" (anche tasto `I`; `Esc` chiude le info).
  - Info chiuse: riga minima semitrasparente in basso, "data · album". Mentre un video è in riproduzione è nascosta; torna in pausa o alla fine.
  - Mobile: scheda glass in basso (`MediaInfoGlass`); "N tag ›" apre l'overlay scorrevole con tutti i dettagli.
  - Desktop (≥ 900 px): barra laterale a destra con tutti i dettagli (`MediaInfoDetails`, usato anche dall'overlay mobile). Formattazione in `utils/mediaInfo.ts`.
- **Viewer**: overlay sulla stessa route e sullo stesso componente della griglia (`/` e `/gallery/:mediaId` su `HomeView` → `GalleryView`, stessa istanza grazie a `meta.viewKey`), così scroll e dati non si perdono. Con swipe o frecce si passa al media successivo/precedente: gesture, pinch zoom (fino a 4x), spostamento della foto ingrandita e doppio tap sono di **Swiper** (`swiper`, MIT, modulo Zoom; isolato in `utils/mediaSwiper.ts`, nei test sostituito da un finto). Le slide sono solo precedente, corrente e successivo (i video accanto mostrano l'anteprima, non partono); a fine swipe il viewer chiede il cambio di media e Swiper si riallinea senza animazione (2026-12-18, issue #62: prima uno swipe fatto a mano scambiava il pinch per uno swipe). Non riscrivere le gesture a mano; all'uscita la griglia torna sul media di partenza. Video (2026-12-18): ogni slide video ha il suo `<video>` (`preload="none"`) già a tutto schermo anche accanto al media corrente; al cambio di media riparte lo stesso elemento e gli altri vanno in pausa, così non c'è sfarfallio. L'anteprima (`THUMB_LARGE`) è un `<media-poster-image slot="poster">`, che Media Chrome toglie solo all'evento `playing` (primo fotogramma pronto) o dopo un seek; non si usa l'attributo `poster` del `<video>`, perché iOS lo toglie appena il video inizia a caricare e lascia un fotogramma vuoto. Controlli di **Media Chrome** (`media-chrome`, MIT, web component caricati con `import()` all'apertura del viewer; `isCustomElement` per i tag `media-*` in `vite.config.ts`) al posto di quelli nativi, che su iOS si prendevano gli swipe: play/pausa, barra di avanzamento e minutaggio (con margine di 12 px, o la safe area, dai bordi), nascosti dopo 2 s di riproduzione. Un tocco sulla barra blocca lo swipe (`MediaSwiper.lockSwipe`) fino a `pointerup`/`touchend`/`touchcancel`: la classe `swiper-no-swiping` non funziona attraverso gli shadow DOM annidati di Media Chrome, e `pointercancel` arriva già all'inizio del trascinamento. `ce-la-react` (dipendenza di media-chrome per l'entry React) ha il peer `react` reso facoltativo in `pnpm-workspace.yaml`, così React non si installa.
- **Interazione (versione attuale)**:
  - Desktop: il click sull'anteprima apre sempre il media; si seleziona solo con il pallino in alto a destra. Esc esce dalla selezione. Il tasto destro è stato rimosso. **[verificato]** Lo shift-click a range non è implementato (nel frontend non c'è gestione di `shiftKey`).
  - Mobile: fuori dalla selezione, tap apre e long-press avvia la selezione; durante la selezione, tap seleziona/deseleziona e long-press apre comunque il media.
- **Toolbar mobile** (fatta: `GalleryToolbar`, `FilterSheet`, `SelectionBar`, store `tags.ts`):
  - In alto a sinistra il menu delle sezioni (icona hamburger: Galleria, Pic of the day, Accadde oggi, Mi sento fortunato, Mappa e, con i permessi, Social e Cestino) e il filtro, che apre un bottom sheet a scomparsa dall'alto.
  - In alto a destra "Seleziona", che diventa "Annulla" (testuale) durante la selezione, e l'avatar con l'email e "Esci".
  - `RouterView` usa come `key` `meta.viewKey` o, se manca, il nome della rotta: galleria, "Accadde oggi" e "Pic of the day" hanno istanze separate di `GalleryView`, mentre `/` e `/gallery/:mediaId` condividono la stessa. [superato] `meta.ownToolbar`.
  - In basso a destra le azioni sui selezionati, senza contatore (i pallini numerati sulle miniature bastano; con i pulsanti del social si sovrapponeva): download ed elimina (nel Cestino: ripristina ed elimina definitivamente). Condividi è ancora da fare.
- **Accadde oggi** (`/on-this-day/:mediaId?`, `GalleryView` con `mode="onThisDay"`, store `onThisDay.ts`): media con giorno/mese di oggi (Europe/Rome) di tutti gli anni, dal più recente, con un'intestazione per anno (`PhotoGrid` `sections-by-year`). Nessun filtro né ordinamento; al ritorno sulla pagina (`visibilitychange`) ricarica se il giorno è cambiato.
- **Pic of the day** (`/pic-of-the-day/:mediaId?`, `GalleryView` con `mode="picOfTheDay"`, store `picOfTheDay.ts`; issue #70): una colonna con un media per giorno, dal più recente, e sopra ogni foto la data ("Oggi · …", "Ieri · …", poi giorno della settimana e data; `utils/picOfTheDay.ts`). La foto tiene le sue proporzioni entro 1:2 e 4:5 (le verticali si tagliano), colonna al massimo di 640 px e centrata (`PhotoGrid` con `captions`; righe in `utils/galleryRows.ts`). Il tap apre il viewer, che scorre tra i giorni. Un media uscito in più giorni compare una volta, sul giorno più recente. Nessun filtro; al ritorno sulla pagina ricarica se il giorno è cambiato. [superato] "Pics of the day" con la griglia dei 12 media del giorno; prima ancora il viewer diretto su un solo media (`PicOfTheDayView`).
- **Mi sento fortunato** (`/lucky/:mediaId?`, `GalleryView` con `mode="lucky"`, store `lucky.ts`; issue #61): apre subito il viewer su un media a caso (o su quello del link, se esiste ancora; altrimenti uno a caso) e prepara già il successivo. "Più fortunato" in alto nel viewer, lo swipe in avanti e la freccia passano a un altro media a caso; lo swipe indietro ripercorre quelli già usciti nella visita, e un media già uscito non si ripete (3 tentativi, poi la sezione si ferma). Ogni apertura dal menu riparte da zero; chiudendo il viewer si torna alla galleria (`gridRoute('lucky')` è `home`).
- **Mappa** (`/map`, `MapView`, store `map.ts`; issue #67): **MapLibre GL** (`maplibre-gl`, BSD-3: eccezione alla regola MIT/Apache approvata dal proprietario il 2026-12-26) con le tile vettoriali di **OpenFreeMap** (stili `liberty` e `dark`, seguono il tema; nomi in italiano dove ci sono; nessuna chiave), isolata in `utils/mediaMap.ts` (nei test un finto) e caricata solo nella sezione (chunk a parte, ~270 KB gzip). CSP: `connect-src` con `https://tiles.openfreemap.org`. ⚠️ Il worker di MapLibre (`maplibre-gl-worker.mjs`) si cerca accanto al modulo, che nel build di Vite non c'è: `mediaMap.ts` lo importa con `?url` e lo passa a `setWorkerUrl` (servito dal nostro dominio, `worker-src 'self'` basta); senza, la mappa resta vuota con "Worker failed to load". Ogni fine spostamento chiede i gruppi dell'area visibile (le risposte superate si ignorano); la prima volta parte dal mondo intero e si adatta a tutti i gruppi; tornando sulla sezione ritrova posizione e zoom. Segnaposto: cerchio con il numero, oppure (fino a 50 media) la copertina con il numero. Gesti (`utils/markerGestures.ts`): tap = zoom sul gruppo, oppure la galleria se ha al massimo 50 media (o sono tutti nello stesso punto); pressione prolungata (500 ms) o doppio click = sempre la galleria; pinch e trascinamento sono di MapLibre. I filtri della mappa partono da quelli della galleria alla prima apertura, poi sono suoi (stesso pannello). Aprire un gruppo porta alla galleria con i filtri della mappa e l'area del gruppo (`GalleryFilters.area`, query string `area=minLat,minLon,maxLat,maxLon`, `utils/galleryQuery.ts`): nel pannello dei filtri compare "Posizione · Area scelta sulla mappa" con "Rimuovi".
- **Filtri (fatti)**: per tag (raggruppati namespace/name), tipo di media, data di scatto ("Dal"/"Al", campi data nativi, anche uno solo; issue #66, 2026-12-21) e ordinamento per `takenAt` asc/desc. Le date sono giorni di Roma inclusi, convertiti in `takenAfter`/`takenBefore` da `utils/dateFilter.ts` (inizio del primo giorno, ultimo millisecondo dell'ultimo); query string `from`/`to` (`AAAA-MM-GG`). I filtri attivi sono **riflessi nella query string** e sopravvivono a un F5. Ricerca testuale eventualmente in una seconda fase.
- **Azioni multiple**: download (zip dal backend; con un solo media selezionato il file senza zip) e share (zip dal backend + pannello di condivisione di sistema).

### Service worker — rimosso
- [superato] Cache separate per preview (10 MB) e full-res (100 MB) con LRU; poi TTL di 2 minuti e cache solo per le risposte OK.
- **Stato attuale**: niente service worker, la cache è lasciata al browser. `main.ts` non registra più nulla: all'avvio deregistra i worker esistenti e svuota la Cache Storage.
- `public/sw.js` resta come *kill switch*: cancella le cache, si deregistra e ricarica le pagine. **Non eliminarlo**: senza il file nginx risponderebbe con `index.html` e i worker già installati non si aggiornerebbero mai.
- Di conseguenza non c'è un vero supporto offline: senza rete l'app non si carica (succedeva già prima, perché il worker non aveva un handler `fetch`).

## 6. Ingestion

- Gira su un PC Windows separato. Scansiona i file (dalla sincronizzazione OneDrive dei telefoni), converte tutto in JPEG/MP4, genera le 3 versioni ridotte e un manifest JSON di metadati, poi carica sul backend. Lo storage riceve solo versioni convertite, mai l'originale. Deve essere il più automatico possibile (niente GUI) e non serve che sia in tempo reale.
- **Versione Java**: `pathfinder-ingestion-java/` (Java 21 + Maven, dettagli nel suo README), collaudata su dati reali. [superato] gli script Python in `pathfinder-ingestion/`, rimossi il 2026-12-14: manifest, nomi dei tag EXIF e formato delle date restano compatibili con i media già caricati da lì.
  - A runtime solo JDK + Jackson + JSch (`com.github.mwiede:jsch`, supporta ed25519). Parsing manuale degli argomenti.
  - File d'appoggio in **JSON Lines** (non CSV): `state.jsonl` (stato per file sorgente, registro in sola aggiunta compattato all'avvio) e `asset-cleanup.jsonl`. Sostituiscono `uploaded.csv` e `upload-failures.csv`.
  - Due main: `PreparationMain` (prepara e carica subito ogni file riuscito) e `IngestionMain` (ritenta i falliti, carica i manifest corretti a mano, elimina gli asset orfani delle versioni precedenti). ffmpeg, exiftool e ImageMagick vengono invocati da Java.
  - **Due thread** in `PreparationMain` (2026-12-17): la preparazione mette i media pronti in una coda di 20 posti (`BackgroundUploads`) e il thread `upload` li invia; appena parte, invia prima l'arretrato già pronto (`IngestionService.pendingSha256`). Fine quando la preparazione è finita e coda e arretrato sono vuoti; un errore grave nel thread di invio ferma anche la preparazione. Stato e manifest di un media si toccano solo con il lock del suo sha256 (`ShaLocks`); `StateStore` e `CleanupStore` sono `synchronized`.
  - Log a schermo con data e ora di Roma all'inizio di ogni riga (`EventLog`) e riepilogo finale con file trovati/elaborati, tempo di preparazione e tempo di invio separati, ok e ko (`RunReport`, 2026-12-17). Le durate si misurano con un `Ticker` iniettato (nei test `FakeTicker`).
  - ⚠️ Il jar shaded deve avere `Multi-Release: true`, altrimenti JSch non supporta le chiavi ed25519.
  - **Lancio pianificato** (`run-scheduled.ps1` + `scheduled.json` locale, Utilità di pianificazione): tutte le alberature di OneDrive in un solo container e una sola cartella di output, così lo stato è unico e una foto in più alberature riceve l'unione degli album. Ogni radice si monta in `/app/input/<4 cifre>` (`0001`, `0002`): formato già escluso dagli album, quindi i nomi delle radici non diventano album; il mount entra nei path di `state.jsonl` e non va più cambiato. Test: `test-run-scheduled.ps1` (pwsh, workflow `ingestion-scripts.yml`).
  - **Spazio su disco**: gli asset locali `v{N}/` di un media si eliminano appena l'API conferma l'invio (`IngestionService.deleteLocalAssets`, 2026-12-17). `--prune-uploaded-assets` (IngestionMain, attivo in `run-scheduled.ps1`) toglie quelli rimasti dei media `UPLOADED` se nessun path con lo stesso sha256 aspetta ancora di caricarli. I manifest in `metadata/` vanno tenuti: servono al riuso per file spostati/duplicati e al cleanup del server dopo un cambio di versione.
  - ⚠️ Immagine Docker: gli HEIC (HEVC) richiedono `libheif-plugin-libde265`, escluso da `--no-install-recommends`; la build lo verifica convertendo `docker/smoke-test.heic`.
  - ⚠️ Immagine Docker su Ubuntu 26.04 (`eclipse-temurin:21-jre-resolute`: libheif 1.21, ImageMagick 7, ffmpeg 8; 2026-12-19). Con Ubuntu 24.04 (libheif 1.17) le foto iPhone in ritratto con HDR (iOS 18+) fallivano con `Non-existing depth image referenced (2.2000)`: la mappa di profondità rimanda anche alla gain map HDR (`tmap`), che libheif 1.17 scarta. La build lo verifica con `docker/smoke-test-depth-gainmap.heic` (struttura ricreata su `smoke-test.heic`, nessun dato personale). Non tornare a una base con libheif 1.17 (la 1.21 funziona; le versioni intermedie non sono state provate).
  - ⚠️ Video iPhone con audio spaziale (2026-12-26): accanto all'AAC stereo c'è una traccia APAC a 4 canali, anch'essa "default", che ffmpeg non decodifica; senza `-map` la sceglieva (più canali) e la preview falliva con `no decoder found for: none`. `makeVideoScaled` usa `-map 0:v:0 -map 0:a:0?`. I file falliti si ritentano con `--retry-failed`.
  - ⚠️ Gli script eseguiti da Linux (`*.sh`, `mvnw`) devono restare LF anche nei checkout Windows: lo impone `.gitattributes`, lo verifica `scripts/test-line-endings.sh` (workflow `line-endings.yml`). Con CRLF il container fallisce con `exec /app/docker-entrypoint.sh: no such file or directory`; il Dockerfile dell'ingestion toglie comunque i `\r`.
- **Regole**:
  - Se la preparation di un file va a buon fine, ne avvia subito l'ingestion.
  - Se falliscono i metadati, scrive comunque il manifest parziale e le 3 versioni ridotte ma **non** li invia, così il JSON si può correggere a mano.
  - Stati in `state.jsonl`: `PREPARED`, `INCOMPLETE` (manifest parziale, mai sovrascritto), `PREP_FAILED` (si ritenta solo con `--retry-failed`), `UPLOAD_FAILED`, `UPLOADED`.
  - Il controllo "già elaborato" usa path + dimensione + data di ultima modifica **senza aprire il file**: con OneDrive Files On-Demand non deve scaricarlo. Lo sha256 si calcola solo per file nuovi o cambiati; se coincide con un contenuto già elaborato (spostato, rinominato, duplicato) gli asset si riusano e si rimanda solo il manifest.
  - Stessa foto in più cartelle: un solo media con l'unione degli album.
  - ⚠️ **Bump di `Pipeline.VERSION`**: la cartella nuova `v<N>/` sul server nasce senza scrittura per il gruppo e il backend non potrebbe cancellarne i file (Cestino). Dopo il primo upload ridare `g+ws` alle cartelle nuove (procedura in platform-3 `stacks/README.md`, "Cartella dei media di pathfinder").
  - [superato] Retrocompatibilità con le ~10k foto già caricate senza re-upload: con `PIPELINE_VERSION = 4` si riprocessa tutto (fix dell'orientamento delle miniature).
  - Una nuova ingestion dello stesso sha256 sostituisce solo i tag `AUTOMATIC`: quelli `USER_INPUT` restano (`MediaIngestionService`).
  - Errori: se l'upload fallisce, pulizia di quanto caricato, skip e log. Prima, ogni operazione SFTP fa fino a 3 tentativi (il 2° dopo 5 s, il 3° dopo altri 30 s) con una connessione nuova (`RetryingRemoteStore`), con keepalive SSH ogni 15 s: il 2026-12-17 una caduta della connessione dal lato del PC (`Connection reset by peer` nel journal del Raspberry) faceva fallire tutti i file seguenti, perché il canale rotto veniva riusato. Se falliscono metadati o preview, skip e log. Un manifest locale malformato fa fallire solo quel media (l'API riceve un manifest per volta, non batch).
- **Tag delle cartelle**: `TagBuilder` genera `source=FOLDER_PATH`, namespace **"Etichetta"**, name **"Album"**, value = nome della cartella (un solo tag, così più voci nel filtro vanno in OR). Esclude le cartelle anno/mese (`Pipeline.EXCLUDED_ALBUM_FOLDER_PATTERNS`). Da verificare se i media già caricati in DB hanno ancora i vecchi tag "cartella".
- Duplicati da compressioni diverse: non è un problema atteso.

## 7. Backlog

**Alta priorità**
- Condivisione da mobile (long-press sulla preview): ora condivide un link, deve condividere il **file**.

**Da fare**
- Social login (Meta/Google/Apple) e registrazione con email
- Filtro per tipo di media (immagine/video)
- Nascondere le frecce del viewer su mobile
- Eventuale migrazione dei vecchi tag "cartella" già in DB → Etichetta/Album (l'ingestion lo fa già per i nuovi file)
- Verificare che Cloudflare tenga in cache i media firmati (query string nella chiave di cache, regola per `jpg`/`mp4`): con URL stabili per 15 giorni dovrebbe funzionare con le impostazioni standard
- Provare un deploy separato di codice e immagine: jar/fe compilati sul PC, immagine standard costruita sul Raspberry con i file aggiunti
- Notifiche ntfy.sh per batch di ingestion falliti e disco sotto soglia
- Uptime check esterno (es. UptimeRobot)

**Seconda fase**
- Upload manuale dall'app
- Ricerca testuale
- Qualità massima (`ORIGINAL`) nel viewer
- Visibilità per utenti/gruppi
- Registrazione Cognito pubblica

**Già fatto** (non rifare): modifica di data, posizione e tag dall'app, Cestino con soft-delete ed eliminazione definitiva dopo 30 giorni, SSO Cognito completo, filtri per tag e ordinamento, toolbar e bottom sheet, migrazione dei media su storage locale con secure_link, URL firmati stabili per la cache, fix del CSP, rimozione di S3 e del service worker, ingestion Java al posto del Python, healthcheck e restart, log rotation, prune + alert disco, `.env` 600 + backup, deploy prod di Cognito.

## 8. Ordine di lavoro concordato in origine
Scaffold backend → 1 API esposta → setup DB → unit test backend → API REST minime → scaffold frontend → unit test frontend → aggiornamento degli script di ingestion. Poi si riprendono le cose mancanti. Buona parte è già fatta: verificare lo stato reale nel codice.
