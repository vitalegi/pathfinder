package it.vitalegi.pathfinder.ingestion;

import it.vitalegi.pathfinder.ingestion.config.UploadConfig;
import it.vitalegi.pathfinder.ingestion.ingest.HttpIngestApi;
import it.vitalegi.pathfinder.ingestion.ingest.IngestionService;
import it.vitalegi.pathfinder.ingestion.ingest.RemoteStore;
import it.vitalegi.pathfinder.ingestion.ingest.RetryingRemoteStore;
import it.vitalegi.pathfinder.ingestion.ingest.SftpRemoteStore;
import it.vitalegi.pathfinder.ingestion.log.EventLog;
import it.vitalegi.pathfinder.ingestion.log.Ticker;
import it.vitalegi.pathfinder.ingestion.state.ShaLocks;
import it.vitalegi.pathfinder.ingestion.state.CleanupStore;
import it.vitalegi.pathfinder.ingestion.state.DirectoryLock;
import it.vitalegi.pathfinder.ingestion.state.StateStore;

import java.io.Closeable;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;

/** Risorse condivise dai due main: lock, stato, cleanup, log ed eventuale upload. */
final class PipelineContext implements Closeable {

    final Path sourceDir;
    final Path outputDir;
    final Clock clock = Clock.systemUTC();
    final Ticker ticker = Ticker.SYSTEM;
    /** Inizio dell'esecuzione, per la durata totale nel riepilogo. */
    final long startNanos = ticker.nanoTime();
    final DirectoryLock lock;
    final StateStore state;
    final CleanupStore cleanup;
    final EventLog log;
    private RemoteStore remote;

    PipelineContext(Path sourceDir, Path outputDir, String logFile) throws IOException {
        this.sourceDir = sourceDir.toAbsolutePath().normalize();
        this.outputDir = outputDir.toAbsolutePath().normalize();
        Files.createDirectories(this.outputDir.resolve(Pipeline.METADATA_DIR));
        this.lock = DirectoryLock.acquire(this.outputDir.resolve(Pipeline.LOCK_FILE));
        this.state = StateStore.open(this.outputDir.resolve(Pipeline.STATE_FILE));
        this.cleanup = CleanupStore.open(this.outputDir.resolve(Pipeline.CLEANUP_FILE));
        this.log = new EventLog(this.outputDir.resolve(logFile), System.out, clock);
        if (state.invalidLines() > 0) {
            log.info("Attenzione: " + state.invalidLines() + " righe non valide scartate da " + Pipeline.STATE_FILE);
        }
    }

    /** Lock per sha256 condivisi da preparazione e invio. */
    final ShaLocks locks = new ShaLocks();

    IngestionService ingestion(UploadConfig config) {
        remote = RetryingRemoteStore.withDefaults(new SftpRemoteStore(config), log::info);
        return new IngestionService(sourceDir, outputDir, state, cleanup, remote, new HttpIngestApi(config.apiUrl(), config.apiKey()), //
                config.remoteBaseDir(), log, clock, ticker, locks);
    }

    @Override
    public void close() throws IOException {
        try (lock; state; cleanup; log) {
            if (remote != null) {
                remote.close();
            }
        }
    }
}
