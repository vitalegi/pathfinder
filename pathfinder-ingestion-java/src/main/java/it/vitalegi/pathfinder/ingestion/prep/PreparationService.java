package it.vitalegi.pathfinder.ingestion.prep;

import it.vitalegi.pathfinder.ingestion.Pipeline;
import it.vitalegi.pathfinder.ingestion.ingest.Uploads;
import it.vitalegi.pathfinder.ingestion.log.EventLog;
import it.vitalegi.pathfinder.ingestion.log.Ticker;
import it.vitalegi.pathfinder.ingestion.manifest.Manifest;
import it.vitalegi.pathfinder.ingestion.manifest.Manifest.Tag;
import it.vitalegi.pathfinder.ingestion.manifest.ManifestIo;
import it.vitalegi.pathfinder.ingestion.metadata.TagBuilder;
import it.vitalegi.pathfinder.ingestion.state.CleanupEntry;
import it.vitalegi.pathfinder.ingestion.state.CleanupStore;
import it.vitalegi.pathfinder.ingestion.state.ShaLocks;
import it.vitalegi.pathfinder.ingestion.state.StateRecord;
import it.vitalegi.pathfinder.ingestion.state.StateStore;
import it.vitalegi.pathfinder.ingestion.state.Status;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Decide cosa fare di ogni file sorgente e lo prepara; se la preparation va a buon fine e l'upload è
 * configurato, ne chiede subito l'invio a {@link Uploads} (in produzione un thread separato, così la
 * preparazione passa al file successivo mentre il media viene caricato). Stato e manifest di un media si
 * toccano solo con il suo lock ({@link ShaLocks}), condiviso con il thread di invio.
 *
 * <p>Controllo "già elaborato": path, dimensione e data di modifica uguali a quelli registrati alla
 * versione corrente → il file si salta senza aprirlo (con OneDrive Files On-Demand non viene scaricato).
 * Lo sha256 si calcola solo per i file nuovi o cambiati; se coincide con un contenuto già elaborato
 * (file spostato, rinominato o duplicato) gli asset si riusano e cambia solo il manifest.</p>
 */
public class PreparationService {

    public enum Outcome {SKIPPED, PREPARED, INCOMPLETE, FAILED, REUSED, LIMIT_REACHED}

    public static final class Summary {
        /** File sorgente trovati. */
        public int found;
        /** File elaborati in questa esecuzione (non già aggiornati, entro il limite). */
        public int worked;
        /** Tempo speso a preparare (sha256, metadati, miniature), invii esclusi. */
        public long prepareNanos;
        /** Tempo speso negli invii (asset via SFTP e manifest all'API); con il thread di invio si sovrappone alla preparazione. */
        public long uploadNanos;
        public int skipped;
        public int prepared;
        public int incomplete;
        public int failed;
        public int reused;
        public int uploaded;
        public int uploadFailed;
    }

    private final Path sourceDir;
    private final Path outputDir;
    private final StateStore state;
    private final CleanupStore cleanup;
    private final Preparer preparer;
    private final Hasher hasher;
    private final EventLog log;
    private final Clock clock;
    private final Ticker ticker;
    private final ShaLocks locks;
    private final Uploads uploads;
    /** Media da inviare dopo il file in elaborazione: si chiede l'invio fuori dal lock, perché la coda può essere piena. */
    private String pendingUpload;

    /** @param uploads null per preparare senza caricare */
    public PreparationService(Path sourceDir, Path outputDir, StateStore state, CleanupStore cleanup, Preparer preparer,
                              Hasher hasher, EventLog log, Clock clock, Ticker ticker, ShaLocks locks, Uploads uploads) {
        this.sourceDir = sourceDir;
        this.outputDir = outputDir;
        this.state = state;
        this.cleanup = cleanup;
        this.preparer = preparer;
        this.hasher = hasher;
        this.log = log;
        this.clock = clock;
        this.ticker = ticker;
        this.locks = locks;
        this.uploads = uploads;
    }

    /**
     * Prepara i file e aspetta la fine degli invii chiesti.
     *
     * @throws Uploads.UploadsFailedException se il thread di invio si ferma per un errore grave
     */
    public Summary run(List<SourceFile> files, Integer limit, boolean retryFailed) {
        Summary summary = new Summary();
        try {
            prepareAll(files, limit, retryFailed, summary);
        } finally {
            if (uploads != null) {
                Uploads.Stats stats = uploads.finish();
                summary.uploaded = stats.uploaded();
                summary.uploadFailed = stats.failed();
                summary.uploadNanos = stats.nanos();
            }
        }
        return summary;
    }

    private void prepareAll(List<SourceFile> files, Integer limit, boolean retryFailed, Summary summary) {
        summary.found = files.size();
        int worked = 0;
        int index = 0;
        for (SourceFile file : files) {
            index++;
            if (isUpToDate(file, retryFailed)) {
                summary.skipped++;
                continue;
            }
            if (limit != null && worked >= limit) {
                log.info("\nLimite di " + limit + " file raggiunto, mi fermo qui (rilancia per continuare).");
                break;
            }
            worked++;
            summary.worked = worked;
            log.info("[" + index + "/" + files.size() + "] " + file.relativePath());
            Outcome outcome;
            long start = ticker.nanoTime();
            pendingUpload = null;
            try {
                outcome = process(file);
            } catch (IOException | RuntimeException e) {
                log.event("unexpected", file.relativePath(), null, e.toString());
                outcome = Outcome.FAILED;
            }
            summary.prepareNanos += ticker.nanoTime() - start;
            if (pendingUpload != null && uploads != null) {
                // fuori dal try: se il thread di invio è fermo la preparazione si interrompe
                uploads.submit(pendingUpload);
            }
            switch (outcome) {
                case PREPARED -> summary.prepared++;
                case INCOMPLETE -> summary.incomplete++;
                case FAILED -> summary.failed++;
                case REUSED -> summary.reused++;
                default -> {
                }
            }
        }
    }

    /** Vero se il file non va rielaborato; decide solo dagli attributi, senza leggere il contenuto. */
    boolean isUpToDate(SourceFile file, boolean retryFailed) {
        Optional<StateRecord> record = state.get(file.relativePath());
        if (record.isEmpty()) {
            return false;
        }
        StateRecord r = record.get();
        if (r.version() != Pipeline.VERSION || !r.sameFingerprint(file.relativePath(), file.size(), file.lastModified())) {
            return false;
        }
        return r.status() != Status.PREP_FAILED || !retryFailed;
    }

    Outcome process(SourceFile file) throws IOException {
        String sha256 = hasher.sha256(file.absolutePath());
        var lock = locks.of(sha256);
        lock.lock();
        try {
            return processLocked(file, sha256);
        } finally {
            lock.unlock();
        }
    }

    private Outcome processLocked(SourceFile file, String sha256) throws IOException {
        Optional<StateRecord> previous = state.get(file.relativePath());

        if (previous.isPresent() && previous.get().version() < Pipeline.VERSION) {
            scheduleCleanup(previous.get(), file);
        }
        if (previous.isPresent() && !previous.get().sha256().equals(sha256)) {
            log.event("content-changed", file.relativePath(), sha256, "contenuto cambiato rispetto a " + previous.get().sha256() //
                    + ": il media precedente resta nel backend");
        }

        List<String> albums = TagBuilder.albumsFromPaths(file.relativePath(), otherExistingPaths(sha256, file.relativePath()));

        Optional<StateRecord> awaitingFix = state.bySha(sha256).stream() //
                .filter(r -> r.version() == Pipeline.VERSION && r.status() == Status.INCOMPLETE).findFirst();
        if (awaitingFix.isPresent()) {
            // il manifest può essere già stato corretto a mano: non va sovrascritto
            log.event("incomplete", file.relativePath(), sha256, "manifest in attesa di correzione manuale (" + ManifestIo.path(outputDir, sha256) + ")");
            state.put(record(file, sha256, Status.INCOMPLETE, awaitingFix.get().assetsUploaded(), awaitingFix.get().message()));
            return Outcome.INCOMPLETE;
        }

        Optional<StateRecord> sameContent = reusableRecord(sha256);
        if (sameContent.isPresent()) {
            return reuse(file, sha256, albums, sameContent.get());
        }

        Preparer.Result result = preparer.prepare(file, sha256, albums);
        ManifestIo.write(outputDir, result.manifest());
        for (Manifest.Failure f : result.manifest().failures()) {
            log.event(f.stage(), file.relativePath(), sha256, f.reason());
        }
        state.put(record(file, sha256, result.status(), false, failureMessage(result.manifest())));

        return switch (result.status()) {
            case PREPARED -> {
                pendingUpload = sha256;
                yield Outcome.PREPARED;
            }
            case INCOMPLETE -> Outcome.INCOMPLETE;
            default -> Outcome.FAILED;
        };
    }

    /**
     * Stesso contenuto già elaborato con un altro path: niente rigenerazione degli asset. Si aggiorna il
     * manifest (path corrente, album di tutti i path) e lo si rimanda solo se gli album sono cambiati.
     */
    private Outcome reuse(SourceFile file, String sha256, List<String> albums, StateRecord existing) throws IOException {
        Manifest old = ManifestIo.read(outputDir, sha256);
        List<Tag> tags = new ArrayList<>(TagBuilder.folderTags(albums));
        old.tags().stream().filter(t -> !TagBuilder.isFolderTag(t)).forEach(tags::add);
        boolean tagsChanged = !Set.copyOf(old.tags()).equals(Set.copyOf(tags));
        ManifestIo.write(outputDir, old.withSourceAndTags(file.relativePath(), file.fileName(), tags));

        String origin = existing.path().equals(file.relativePath()) ? "contenuto invariato" : "stesso contenuto di " + existing.path();
        log.event("reuse", file.relativePath(), sha256, origin + ": asset riusati" + (tagsChanged ? ", album aggiornati" : ""));
        if (existing.status() == Status.UPLOADED) {
            if (tagsChanged) {
                state.put(record(file, sha256, Status.PREPARED, true, null));
                pendingUpload = sha256;
            } else {
                state.put(record(file, sha256, Status.UPLOADED, true, null));
            }
        } else {
            state.put(record(file, sha256, existing.status(), existing.assetsUploaded(), existing.message()));
            if (existing.status() == Status.PREPARED) {
                pendingUpload = sha256;
            }
        }
        return Outcome.REUSED;
    }

    /**
     * Un record con lo stesso sha256 alla versione corrente, con manifest e asset utilizzabili: un altro
     * path (file spostato o duplicato) o lo stesso path con la sola data di modifica cambiata.
     */
    private Optional<StateRecord> reusableRecord(String sha256) {
        return state.bySha(sha256).stream() //
                .filter(r -> r.version() == Pipeline.VERSION) //
                .filter(r -> r.status() == Status.UPLOADED || r.status() == Status.PREPARED || r.status() == Status.UPLOAD_FAILED) //
                .filter(r -> Files.isRegularFile(ManifestIo.path(outputDir, sha256))) //
                .findFirst();
    }

    /** Altri path con lo stesso contenuto che esistono ancora: i loro album si uniscono a quelli del file. */
    private List<String> otherExistingPaths(String sha256, String excludedPath) {
        return state.bySha(sha256).stream() //
                .map(StateRecord::path) //
                .filter(p -> !p.equals(excludedPath)) //
                .filter(p -> Files.exists(sourceDir.resolve(p))) //
                .toList();
    }

    /**
     * Bump di versione: gli storagePath del manifest precedente diventano orfani sul server. Vanno salvati
     * prima che il manifest venga sovrascritto; li elimina l'ingestion dopo il caricamento della nuova versione.
     */
    private void scheduleCleanup(StateRecord previous, SourceFile file) {
        Path manifestPath = ManifestIo.path(outputDir, previous.sha256());
        if (!Files.isRegularFile(manifestPath)) {
            return;
        }
        try {
            var manifest = ManifestIo.readTree(outputDir, previous.sha256());
            String now = clock.instant().toString();
            Set<String> seen = new HashSet<>();
            List<CleanupEntry> entries = ManifestIo.storagePaths(manifest).stream() //
                    .filter(p -> !p.startsWith(Pipeline.versionPrefix())) //
                    .filter(seen::add) //
                    .map(p -> new CleanupEntry(previous.sha256(), p, previous.version(), now)) //
                    .toList();
            cleanup.addAll(entries);
        } catch (IOException e) {
            log.event("cleanup-scan", file.relativePath(), previous.sha256(), "manifest precedente illeggibile: " + e.getMessage());
        }
    }

    private StateRecord record(SourceFile file, String sha256, Status status, boolean assetsUploaded, String message) {
        return new StateRecord(file.relativePath(), file.size(), file.lastModified(), sha256, Pipeline.VERSION, status, //
                assetsUploaded, clock.instant().toString(), message);
    }

    private static String failureMessage(Manifest manifest) {
        if (manifest.failures().isEmpty()) {
            return null;
        }
        return String.join("; ", manifest.failures().stream().map(f -> f.stage() + ": " + f.reason()).toList());
    }
}
