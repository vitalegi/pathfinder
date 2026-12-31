# pathfinder-ingestion-java

Ingestion dei media in Java 21 + Maven (ha sostituito i vecchi script Python).
A runtime le dipendenze sono solo JDK, Jackson e JSch (`com.github.mwiede:jsch`, fork mantenuto con supporto ed25519).
Gli argomenti si leggono a mano, i file d'appoggio sono in JSON Lines.

Ci sono due main:

| Main | Cosa fa |
|---|---|
| `PreparationMain` | Genera miniature, preview e manifest di ogni foto/video. **Carica subito**, in un thread separato, ogni file preparato correttamente e l'arretrato già pronto, se la configurazione di upload è presente. |
| `IngestionMain` | Carica ciò che è rimasto indietro: upload falliti, file preparati con `--no-upload` e manifest incompleti corretti a mano. Poi elimina dal server gli asset delle versioni precedenti. |

## Build

```bash
mvn clean package
```

Produce `target/pathfinder-ingestion.jar`, un jar unico con le dipendenze.

I test girano sempre. `RealToolsTest` usa i tool veri e si salta da solo se `magick`, `exiftool`, `ffmpeg` e `ffprobe` non sono nel PATH.

## Esecuzione

### Docker (consigliato)

L'immagine contiene già exiftool, ffmpeg e ImageMagick:

```bash
mvn clean package
```

```bash
docker build -t vitalegi/pathfinder-ingestion-java .
```

```bash
docker run --rm --env-file .env.prod -v "C:\Foto:/app/input:ro" -v "C:\a\tmp\out:/app/output" -v "C:/Users/me/.ssh/raspberrypi5:/app/.ssh/raspberrypi5:ro" vitalegi/pathfinder-ingestion-java preparation /app/input /app/output
```

Al posto di `preparation` si usa `ingestion` per l'altro main. `run-prod.ps1` esegue i due passi uno dopo l'altro.

`exec /app/docker-entrypoint.sh: no such file or directory` vuol dire che lo script è stato copiato con fine riga CRLF
(checkout su Windows con `core.autocrlf=true`). `.gitattributes` impone LF agli script `.sh` e il Dockerfile toglie
comunque gli eventuali `\r`. Basta ricostruire l'immagine.

### Lancio pianificato (più alberature)

`run-scheduled.ps1` esegue `preparation` e poi `ingestion` su tutte le alberature, senza attese da tastiera: è pensato
per l'Utilità di pianificazione di Windows. Dopo il primo caricamento un lancio elabora solo i file nuovi o cambiati
(il controllo usa path, dimensione e data, senza aprire i file).

- **Configurazione**: copiare `scheduled.sample.json` in `scheduled.json` (non versionato) e indicare file `.env`,
  chiave SSH, cartella di output, cartella dei log e le alberature.
- **Una sola cartella di output per tutte le alberature**: lo stato è unico, quindi una foto presente in più
  alberature riceve l'unione dei loro album. Con output separati, ogni ingestion sostituirebbe gli album dell'altra.
- **`mount` di 4 cifre** (`0001`, `0002`, ...): ogni alberatura si monta in `/app/input/<mount>`. Le 4 cifre sono un
  formato già escluso dagli album, quindi il nome della radice non diventa un album (lo script rifiuta altri nomi).
  Il mount entra nei path di `state.jsonl`: una volta scelto non va cambiato, né va scambiato l'ordine.
- **Log**: un file per lancio in `logDir` con l'output di Docker; quelli più vecchi di 60 giorni si cancellano.
- **Exit code**: `0` se i passi sono riusciti (i singoli file falliti restano in `preparation.log.jsonl` e
  `ingestion.log.jsonl`), `2` se la configurazione non è valida, altrimenti quello del passo fallito (es. Docker spento).
- Opzioni: `-Limit <n>` e `-RetryFailed`, passate ai main come `--limit` e `--retry-failed`.
- Gli asset locali di un media si eliminano appena il backend ne conferma l'invio; dopo l'`ingestion`
  `--prune-uploaded-assets` toglie quelli rimasti da lanci precedenti. La cartella di output resta piccola anche
  durante il primo caricamento.

Registrazione (una volta, da PowerShell; parte ogni notte, o appena possibile se il PC era spento):

```bash
$action = New-ScheduledTaskAction -Execute "powershell.exe" -Argument "-NoProfile -ExecutionPolicy Bypass -File `"$PWD\run-scheduled.ps1`""
$trigger = New-ScheduledTaskTrigger -Daily -At 3am
$settings = New-ScheduledTaskSettingsSet -StartWhenAvailable -ExecutionTimeLimit (New-TimeSpan -Hours 12)
Register-ScheduledTask -TaskName "Pathfinder ingestion" -Action $action -Trigger $trigger -Settings $settings
```

Docker Desktop deve essere avviato: l'attività gira nella sessione dell'utente, solo quando è collegato.
I file solo online di OneDrive vanno letti per calcolare lo sha256: prima del primo caricamento conviene provare un
lotto con `-Limit 5` su una cartella solo online.

Il container scrive in UTF-8: `run-scheduled.ps1` e `run-prod.ps1` impostano la console in UTF-8, altrimenti Windows
PowerShell 5.1 usa la codepage OEM e le lettere accentate escono storpiate ("già" → "gi├á") a schermo e nel log.

Test dello script (con `pwsh` su Linux o in WSL; gira anche in CI): `pwsh -NoProfile -File test-run-scheduled.ps1`.

### Direttamente su Windows

Servono Java 21 e nel PATH `exiftool`, `ffmpeg` e ImageMagick 7 (`magick`, con il delegate `heic`: controllare con `magick -version`):

```bash
java -cp target/pathfinder-ingestion.jar it.vitalegi.pathfinder.ingestion.PreparationMain "D:\Foto" "C:\a\tmp\out" --env-file .env.prod
```

### Opzioni

| Opzione | Main | Effetto |
|---|---|---|
| `--file <path>` | entrambi | Solo questo file sorgente (assoluto o relativo alla cartella sorgente). |
| `--limit <n>` | entrambi | Al massimo `n` file da elaborare in questa esecuzione: utile per procedere a lotti con OneDrive Files On-Demand. |
| `--env-file <path>` | entrambi | File di configurazione. Di default `.env` nella cartella corrente, se esiste. Le variabili d'ambiente vincono sul file. |
| `--retry-failed` | preparation | Ritenta anche i file la cui generazione è fallita. |
| `--no-upload` | preparation | Prepara senza caricare. |
| `--prune-uploaded-assets` | ingestion | Alla fine elimina da `v{N}/` gli asset locali rimasti dei media già caricati (quelli caricati in questo lancio sono già stati eliminati subito dopo l'invio). Restano quelli dei media non ancora caricati o falliti. I manifest in `metadata/` non si toccano. |

La configurazione è descritta in `.env.example`. `SFTP_KNOWN_HOSTS` è opzionale: senza, la host key del server non viene verificata.

### Preparazione e invio in parallelo

Con l'upload attivo `PreparationMain` usa due thread:

- **preparazione** (thread principale): sha256, metadati e miniature, entro il limite `--limit`, sui file in ordine
  inverso di path (dall'ultimo al primo: con le cartelle anno/mese prima i più recenti); ogni media pronto va
  in una coda di 20 posti. Se la coda è piena (invii più lenti della preparazione) aspetta, così il disco non si
  riempie di asset in attesa.
- **invio** (thread `upload`): appena parte invia l'**arretrato**, cioè i media già pronti da esecuzioni precedenti
  (gli stessi che caricherebbe `IngestionMain`: preparati, falliti, incompleti corretti a mano), senza limite; poi i
  media della coda, uno alla volta, nell'ordine di arrivo.

Il programma finisce quando la preparazione è terminata e il thread di invio ha svuotato arretrato e coda. Un invio
fallito conta come ko e il thread passa al successivo; se invece il thread di invio si ferma per un errore grave
(es. memoria esaurita) anche la preparazione si interrompe. Stato e manifest di un media si modificano solo con il
lock del suo sha256 (`ShaLocks`): un duplicato preparato mentre lo stesso contenuto è in invio aspetta la fine
dell'invio e poi rimanda il manifest con gli album uniti.

### Log a schermo e riepilogo

Ogni riga a schermo inizia con data e ora di Roma (`2026-12-17 09:21:09`), così si leggono le durate; il log JSON in
`preparation.log.jsonl` / `ingestion.log.jsonl` resta in UTC. Alla fine di ogni main compare un riepilogo:

```
2026-12-17 10:05:12 Riepilogo
  File: 57906 trovati, 4300 già aggiornati, 120 elaborati
  Preparazione: 120 file in 35m 12s (media 17,6 s): ok 115 (di cui 3 riusati), incompleti 2, ko 3
  Invio: 117 media in 12m 05s (media 6,2 s): ok 115, ko 2
  Durata totale: 47m 20s
```

Il tempo di preparazione (sha256, metadati, miniature, compreso il download da OneDrive) e quello degli invii (asset
via SFTP e manifest all'API, arretrato compreso) sono misurati ciascuno nel proprio thread: si sovrappongono, quindi la
loro somma può superare la durata totale. `IngestionMain` riporta solo la riga degli invii.

## Cartella di output

```
output/
├── state.jsonl              stato di ogni file sorgente (una riga JSON per evento, vale l'ultima per path)
├── asset-cleanup.jsonl      asset di versioni precedenti da eliminare dal server
├── preparation.log.jsonl    eventi della preparation (errori, riusi, file incompleti)
├── ingestion.log.jsonl      eventi dell'ingestion
├── metadata/{sha256}.json   manifest inviato a POST /internal/ingest
└── v4/{thumb_small,thumb_large,preview}/{sha256}.jpg|mp4
```

L'asset `ORIGINAL` non ha una copia locale: si carica direttamente dal file sorgente.

Cosa si può cancellare per fare spazio:

- `v{N}/`: gli asset servono solo per caricarli. Si eliminano da soli appena il backend conferma l'invio del media
  (asset e manifest); quelli rimasti da lanci precedenti si eliminano con `--prune-uploaded-assets` (lo fa
  `run-scheduled.ps1`). Un reinvio successivo, per esempio dopo un cambio di album,
  manda solo il manifest. Non cancellarli a mano: quelli dei media non ancora caricati o falliti servono ancora.
- `metadata/`: **no**. Servono a riusare gli asset quando un file viene spostato, rinominato o duplicato (senza, si
  rilegge l'originale e si ricarica tutto) e a eliminare dal server gli asset vecchi dopo un cambio di versione. Sono
  pochi KB l'uno.
Due esecuzioni sulla stessa cartella di output si bloccano a vicenda (`.pathfinder.lock`).

## Come decide cosa elaborare

1. **Path, dimensione e data di modifica uguali** a quelli registrati alla versione corrente: il file si salta **senza aprirlo**. Questi dati si leggono dagli attributi del filesystem, quindi OneDrive non scarica il file.
2. **File nuovo o cambiato**: si calcola lo sha256.
   - Se coincide con un contenuto già elaborato (file spostato, rinominato, duplicato o con la sola data di modifica cambiata), gli asset si riusano. Il manifest si aggiorna e si rimanda solo se gli album sono cambiati.
   - Altrimenti si genera tutto.
3. **Stessa foto in più cartelle**: gli album si uniscono in un solo media.
4. **Bump di `Pipeline.VERSION`**: tutto si rigenera. Gli asset della versione precedente si eliminano dal server solo dopo che la nuova versione dello stesso media è stata caricata.

| Stato | Significato | Preparation | Ingestion |
|---|---|---|---|
| `PREPARED` | Asset e manifest pronti. | — | Carica. |
| `INCOMPLETE` | Metadati incompleti (es. data di scatto mancante). | Non sovrascrive il manifest. | Carica solo quando `_readyForIngestion` è `true`. |
| `PREP_FAILED` | Generazione degli asset fallita. | Ritenta solo con `--retry-failed`. | — |
| `UPLOAD_FAILED` | Upload SFTP o API in errore; gli asset caricati nel tentativo sono già stati rimossi. | — | Ritenta. |
| `UPLOADED` | Caricato. | Salta. | Salta. |

**Connessione SFTP caduta.** Ogni upload ed eliminazione su SFTP fa fino a 3 tentativi (il secondo dopo 5 secondi, il terzo dopo altri 30), ogni
volta con una connessione nuova (`RetryingRemoteStore`); nel log compare `errore SFTP (...): nuovo tentativo`. Un
keepalive SSH ogni 15 secondi fa considerare caduta una connessione che non risponde da un minuto, invece di lasciarla
appesa. Se anche l'ultimo tentativo fallisce il file diventa `UPLOAD_FAILED` e il file successivo riparte comunque da
una connessione nuova.

### Correggere un manifest incompleto

1. Apri `metadata/{sha256}.json`. Il path è scritto nel log, insieme al motivo nel campo `_failures`.
2. Correggi i dati, ad esempio `"takenAt": "2020-01-01T00:00:00+00:00"`.
3. Imposta `"_readyForIngestion": true`.
4. Lancia `IngestionMain`.

I campi che iniziano con `_` non vengono mai inviati al backend.

## Note

- **Orientamento**: le miniature hanno i pixel già ruotati secondo l'EXIF Orientation (`-auto-orient`) e vengono salvate senza EXIF. Le dimensioni dell'originale sono quelle visualizzate.
- **ImageMagick**: il codice invoca `magick`, cioè ImageMagick 7, sia su Windows sia nell'immagine Docker (Ubuntu 26.04).
- **HEIC**: le foto degli iPhone sono HEIC con codifica HEVC. Su Ubuntu il decoder è il pacchetto `libheif-plugin-libde265`, solo consigliato da `libheif1` e quindi da installare esplicitamente (con `--no-install-recommends` mancava: `Unsupported codec (4.3000)`). La build dell'immagine converte `docker/smoke-test.heic` e fallisce se il decoder manca.
- **Video iPhone con audio spaziale**: oltre al video HEVC e all'audio AAC stereo, i `.MOV` recenti hanno una traccia audio APAC a 4 canali (`apac`, che ffmpeg non decodifica) e varie tracce di metadati (`mebx`). Le due tracce audio sono entrambe "default" e ffmpeg, senza indicazioni, sceglie quella con più canali: la preview falliva con `Decoding requested, but no decoder found for: none`. La conversione usa `-map 0:v:0 -map 0:a:0?` (primo video, prima traccia audio se c'è). I file falliti prima della correzione sono `PREP_FAILED`: si ritentano con `-RetryFailed` / `--retry-failed`. `RealToolsTest` riproduce il caso con due tracce AAC "default" (2 e 6 canali).
- **Foto iPhone in ritratto con HDR** (iOS 18+): contengono una mappa di profondità collegata anche alla gain map HDR (elemento `tmap`). libheif 1.17 (Ubuntu 24.04) scarta il `tmap` e fallisce con `Non-existing depth image referenced (2.2000)`; per questo l'immagine usa Ubuntu 26.04 (libheif 1.21). La build converte anche `docker/smoke-test-depth-gainmap.heic`, che ha la stessa struttura (ricavato da `smoke-test.heic`), e fallisce con una libheif che non li apre. I file falliti prima dell'aggiornamento sono `PREP_FAILED`: si ritentano con `-RetryFailed` / `--retry-failed`.
- **Jar unico**: deve avere `Multi-Release: true` nel manifest (configurato nello shade plugin). Senza, JSch non trova il supporto ed25519 del JDK e l'autenticazione con chiave ed25519 fallisce.
