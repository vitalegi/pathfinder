package it.vitalegi.pathfinder.ingestion.ingest;

import it.vitalegi.pathfinder.ingestion.ingest.IngestionService.Outcome;
import it.vitalegi.pathfinder.ingestion.log.EventLog;
import it.vitalegi.pathfinder.ingestion.testutil.FakeTicker;
import it.vitalegi.pathfinder.ingestion.testutil.TestClock;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Timeout(10)
class BackgroundUploadsTest {

    @TempDir
    Path dir;
    EventLog log;
    final ByteArrayOutputStream console = new ByteArrayOutputStream();
    final List<String> sent = new CopyOnWriteArrayList<>();
    final FakeTicker ticker = new FakeTicker();

    @BeforeEach
    void setUp() {
        log = new EventLog(dir.resolve("log.jsonl"), new PrintStream(console, true), TestClock.FIXED);
    }

    @AfterEach
    void tearDown() throws Exception {
        log.close();
    }

    private BackgroundUploads uploads(int capacity, Uploader uploader) {
        return new BackgroundUploads(uploader, capacity, ticker, log);
    }

    @Test
    void backlog_isSentRightAwayAndBeforeTheSubmittedMedia() throws Exception {
        var started = new CountDownLatch(1);
        var uploads = new BackgroundUploads(sha -> {
            sent.add(sha);
            started.countDown();
            return Outcome.UPLOADED;
        }, List.of("old1", "old2"), 10, ticker, log);

        // nessuna submit: l'arretrato parte da solo
        assertTrue(started.await(5, TimeUnit.SECONDS));
        uploads.submit("new");
        var stats = uploads.finish();

        assertEquals(List.of("old1", "old2", "new"), sent);
        assertEquals(3, stats.uploaded());
    }

    @Test
    void finish_waitsForEveryQueuedUploadInSubmissionOrder() {
        var uploads = uploads(10, sha -> {
            sleep(20);
            sent.add(sha);
            return Outcome.UPLOADED;
        });

        uploads.submit("a");
        uploads.submit("b");
        uploads.submit("c");
        var stats = uploads.finish();

        assertEquals(List.of("a", "b", "c"), sent);
        assertEquals(new Uploads.Stats(3, 0, 0), stats);
    }

    @Test
    void finish_countsOkAndKoAndIgnoresMediaWithNothingToSend() {
        var outcomes = Map.of("ok", Outcome.UPLOADED, "ko", Outcome.FAILED, "dup", Outcome.NOTHING_TO_DO);
        var uploads = uploads(10, outcomes::get);

        List.of("ok", "ko", "dup", "ok").forEach(uploads::submit);
        var stats = uploads.finish();

        assertEquals(2, stats.uploaded());
        assertEquals(1, stats.failed());
    }

    @Test
    void finish_measuresTheTimeSpentUploading() {
        var uploads = uploads(10, sha -> {
            ticker.advance(Duration.ofSeconds(3));
            return Outcome.UPLOADED;
        });

        uploads.submit("a");
        uploads.submit("b");

        assertEquals(Duration.ofSeconds(6).toNanos(), uploads.finish().nanos());
    }

    @Test
    void unexpectedErrorOnOneMedia_isCountedAsKoAndTheOthersContinue() {
        var uploads = uploads(10, sha -> {
            if (sha.equals("boom")) {
                throw new IllegalStateException("manifest strano");
            }
            sent.add(sha);
            return Outcome.UPLOADED;
        });

        List.of("a", "boom", "b").forEach(uploads::submit);
        var stats = uploads.finish();

        assertEquals(List.of("a", "b"), sent);
        assertEquals(new Uploads.Stats(2, 1, 0), stats);
        assertTrue(console.toString().contains("manifest strano"), console.toString());
    }

    @Test
    void submit_doesNotWaitForTheUploadInProgress() throws Exception {
        var release = new CountDownLatch(1);
        var started = new CountDownLatch(1);
        var uploads = uploads(5, sha -> {
            started.countDown();
            await(release);
            return Outcome.UPLOADED;
        });

        uploads.submit("a");
        assertTrue(started.await(5, TimeUnit.SECONDS));
        uploads.submit("b");
        uploads.submit("c");

        assertEquals(1, release.getCount(), "le submit sono tornate mentre il primo invio era ancora in corso");
        release.countDown();
        assertEquals(3, uploads.finish().uploaded());
    }

    @Test
    void submit_blocksWhenTheQueueIsFull_soPreparedFilesDoNotPileUpOnDisk() throws Exception {
        var release = new CountDownLatch(1);
        var started = new CountDownLatch(1);
        var uploads = uploads(1, sha -> {
            started.countDown();
            await(release);
            return Outcome.UPLOADED;
        });
        uploads.submit("a");
        assertTrue(started.await(5, TimeUnit.SECONDS));
        uploads.submit("b"); // occupa l'unico posto in coda

        var third = CompletableFuture.runAsync(() -> uploads.submit("c"));
        Thread.sleep(300);

        assertFalse(third.isDone(), "con la coda piena la preparazione aspetta");
        release.countDown();
        third.get(5, TimeUnit.SECONDS);
        assertEquals(3, uploads.finish().uploaded());
    }

    @Test
    void fatalErrorInTheUploadThread_stopsThePreparationAtTheNextSubmit() throws Exception {
        var uploads = uploads(5, sha -> {
            throw new OutOfMemoryError("finto");
        });
        uploads.submit("a");

        var atFinish = assertThrows(Uploads.UploadsFailedException.class, uploads::finish);
        var atSubmit = assertThrows(Uploads.UploadsFailedException.class, () -> uploads.submit("b"));
        assertTrue(atFinish.getMessage().contains("finto"), atFinish.getMessage());
        assertTrue(atSubmit.getMessage().contains("finto"), atSubmit.getMessage());
    }

    @Test
    void finish_withNothingSubmitted_returnsEmptyStats() {
        assertEquals(new Uploads.Stats(0, 0, 0), uploads(5, sha -> Outcome.UPLOADED).finish());
    }

    private static void sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private static void await(CountDownLatch latch) {
        try {
            latch.await(5, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
