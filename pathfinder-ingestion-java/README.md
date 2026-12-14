# pathfinder-ingestion-java

Riscrittura in Java 21 + Maven degli script Python di `pathfinder-ingestion/`.
A runtime le dipendenze sono solo JDK, Jackson e JSch (`com.github.mwiede:jsch`, fork mantenuto con supporto ed25519).
Gli argomenti si leggono a mano, i file d'appoggio sono in JSON Lines.

Ci sono due main:

| Main | Cosa fa |
|---|---|
| `PreparationMain` | Genera miniature, preview e manifest di ogni foto/video. **Carica subito** ogni file preparato correttamente, se la configurazione di upload è presente. |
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

### Direttamente su Windows

Servono Java 21 e i tool nel PATH (vedi `pathfinder-ingestion/README.md` per exiftool, ffmpeg e ImageMagick 7):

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

La configurazione è descritta in `.env.example`. `SFTP_KNOWN_HOSTS` è opzionale: senza, la host key del server non viene verificata (come `AutoAddPolicy` nel Python).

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

### Correggere un manifest incompleto

1. Apri `metadata/{sha256}.json`. Il path è scritto nel log, insieme al motivo nel campo `_failures`.
2. Correggi i dati, ad esempio `"takenAt": "2020-01-01T00:00:00+00:00"`.
3. Imposta `"_readyForIngestion": true`.
4. Lancia `IngestionMain`.

I campi che iniziano con `_` non vengono mai inviati al backend.

## Note

- **Orientamento**: le miniature hanno i pixel già ruotati secondo l'EXIF Orientation (`-auto-orient`) e vengono salvate senza EXIF. Le dimensioni dell'originale sono quelle visualizzate.
- **ImageMagick**: il codice invoca `magick`, cioè ImageMagick 7 su Windows. Nell'immagine Docker (Ubuntu, ImageMagick 6) `magick` è un alias di `convert`.
- **HEIC**: le foto degli iPhone sono HEIC con codifica HEVC. Su Ubuntu il decoder è il pacchetto `libheif-plugin-libde265`, solo consigliato da `libheif1` e quindi da installare esplicitamente (con `--no-install-recommends` mancava: `Unsupported codec (4.3000)`). La build dell'immagine converte `docker/smoke-test.heic` e fallisce se il decoder manca.
- **Jar unico**: deve avere `Multi-Release: true` nel manifest (configurato nello shade plugin). Senza, JSch non trova il supporto ed25519 del JDK e l'autenticazione con chiave ed25519 fallisce.
