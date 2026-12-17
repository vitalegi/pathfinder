package it.vitalegi.pathfinder.ingestion.testutil;

import it.vitalegi.pathfinder.ingestion.Pipeline;
import it.vitalegi.pathfinder.ingestion.ingest.BackgroundUploads;
import it.vitalegi.pathfinder.ingestion.ingest.IngestionService;
import it.vitalegi.pathfinder.ingestion.ingest.SyncUploads;
import it.vitalegi.pathfinder.ingestion.ingest.Uploads;
import it.vitalegi.pathfinder.ingestion.state.ShaLocks;
import it.vitalegi.pathfinder.ingestion.log.EventLog;
import it.vitalegi.pathfinder.ingestion.prep.PreparationService;
import it.vitalegi.pathfinder.ingestion.prep.Preparer;
import it.vitalegi.pathfinder.ingestion.prep.SourceFile;
import it.vitalegi.pathfinder.ingestion.prep.SourceScanner;
import it.vitalegi.pathfinder.ingestion.state.CleanupStore;
import it.vitalegi.pathfinder.ingestion.state.StateStore;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.List;

/** Ambiente di test completo: cartelle, stato, strumenti e server finti. */
public class Harness implements AutoCloseable {

    public final Path src;
    public final Path out;
    public final FakeMediaTools tools = new FakeMediaTools();
    public final CountingHasher hasher = new CountingHasher();
    public final FakeRemoteStore remote = new FakeRemoteStore();
    public final FakeIngestApi api = new FakeIngestApi();
    public final FakeTicker ticker = new FakeTicker();
    public final ShaLocks locks = new ShaLocks();
    /** Invii nello stesso thread della preparazione (tempi deterministici); di default in un thread separato. */
    public boolean syncUploads;
    public final ByteArrayOutputStream console = new ByteArrayOutputStream();
    public StateStore state;
    public CleanupStore cleanup;
    public EventLog log;

    public Harness(Path root) throws IOException {
        this.src = Files.createDirectories(root.resolve("src"));
        this.out = Files.createDirectories(root.resolve("out"));
        reopen();
    }

    /** Riapre stato e cleanup da disco, come una nuova esecuzione. */
    public void reopen() throws IOException {
        close();
        state = StateStore.open(out.resolve(Pipeline.STATE_FILE));
        cleanup = CleanupStore.open(out.resolve(Pipeline.CLEANUP_FILE));
        log = new EventLog(out.resolve(Pipeline.PREPARATION_LOG), new PrintStream(console, true), TestClock.FIXED);
    }

    public IngestionService ingestion() {
        return new IngestionService(src, out, state, cleanup, remote, api, "/media/", log, TestClock.FIXED, ticker, locks);
    }

    public PreparationService preparation(boolean withUpload) {
        return new PreparationService(src, out, state, cleanup, new Preparer(tools, out), hasher, log, TestClock.FIXED, ticker, //
                locks, withUpload ? uploads() : null);
    }

    public Uploads uploads() {
        var ingestion = ingestion();
        return syncUploads ? new SyncUploads(ingestion, ticker) //
                : new BackgroundUploads(ingestion, ingestion.pendingSha256(), 3, ticker, log);
    }

    public PreparationService.Summary prepare(boolean withUpload) throws IOException {
        return preparation(withUpload).run(scan(), null, false);
    }

    public List<SourceFile> scan() throws IOException {
        return SourceScanner.scan(src);
    }

    /** Crea un file sorgente con una foto datata e la registra nell'EXIF finto. */
    public Path photo(String relative, String content) throws IOException {
        Path p = src.resolve(relative);
        Files.createDirectories(p.getParent());
        Files.writeString(p, content);
        Files.setLastModifiedTime(p, FileTime.fromMillis(1_700_000_000_000L));
        tools.exifByFileName.put(p.getFileName().toString(), FakeMediaTools.exif("2025:07:12 18:42:00", "4032 3024", 6));
        return p;
    }

    @Override
    public void close() throws IOException {
        if (state != null) {
            state.close();
            cleanup.close();
            log.close();
        }
    }
}
