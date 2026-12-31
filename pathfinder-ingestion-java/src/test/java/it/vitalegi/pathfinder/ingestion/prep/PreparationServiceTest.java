package it.vitalegi.pathfinder.ingestion.prep;

import it.vitalegi.pathfinder.ingestion.manifest.ManifestIo;
import it.vitalegi.pathfinder.ingestion.state.CleanupEntry;
import it.vitalegi.pathfinder.ingestion.state.StateRecord;
import it.vitalegi.pathfinder.ingestion.state.Status;
import it.vitalegi.pathfinder.ingestion.testutil.Harness;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PreparationServiceTest {

    @TempDir
    Path root;
    Harness h;

    @BeforeEach
    void setUp() throws Exception {
        h = new Harness(root);
    }

    @AfterEach
    void tearDown() throws Exception {
        h.close();
    }

    private StateRecord state(String path) {
        return h.state.get(path).orElseThrow();
    }

    @Test
    void firstRun_preparesAndUploadsImmediately() throws Exception {
        h.photo("Valmalenco/IMG_1.HEIC", "one");

        var summary = h.prepare(true);

        assertEquals(1, summary.prepared);
        assertEquals(1, summary.uploaded);
        var r = state("Valmalenco/IMG_1.HEIC");
        assertEquals(Status.UPLOADED, r.status());
        assertTrue(r.assetsUploaded());
        assertEquals(4, h.remote.files.size());
        assertEquals(1, h.api.payloads.size());
    }

    @Test
    void run_measuresPreparationAndUploadTimeSeparately() throws Exception {
        h.photo("a/IMG_1.HEIC", "one");
        h.photo("b/IMG_2.HEIC", "two");
        h.tools.onGenerate = () -> h.ticker.advance(java.time.Duration.ofSeconds(2)); // 3 miniature per foto
        h.remote.onUpload = () -> h.ticker.advance(java.time.Duration.ofSeconds(1)); // 4 asset per foto
        h.syncUploads = true;

        var summary = h.prepare(true);

        assertEquals(2, summary.found);
        assertEquals(2, summary.worked);
        assertEquals(java.time.Duration.ofSeconds(12).toNanos(), summary.prepareNanos, "il tempo degli invii non conta nella preparazione");
        assertEquals(java.time.Duration.ofSeconds(8).toNanos(), summary.uploadNanos);
    }

    @Test
    void sameContentInTwoAlbums_whileTheFirstUploadIsStillRunning_sendsBothAlbums() throws Exception {
        h.photo("Valmalenco/IMG_1.HEIC", "same");
        h.photo("Engadina/IMG_1-copia.HEIC", "same");
        h.remote.onUpload = () -> {
            try {
                Thread.sleep(30); // invio lento: la preparazione del duplicato arriva mentre è in corso
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        };

        var summary = h.prepare(true);

        assertEquals(Status.UPLOADED, state("Valmalenco/IMG_1.HEIC").status());
        assertEquals(Status.UPLOADED, state("Engadina/IMG_1-copia.HEIC").status());
        assertEquals(4, h.remote.uploads, "gli asset si caricano una volta sola");
        var last = h.api.payloads.getLast().toString();
        assertTrue(last.contains("Valmalenco") && last.contains("Engadina"), last);
        assertEquals(0, summary.uploadFailed);
    }

    @Test
    void uploadThreadDies_stopsThePreparation() throws Exception {
        h.photo("a/IMG_1.HEIC", "one");
        h.photo("b/IMG_2.HEIC", "two");
        h.photo("c/IMG_3.HEIC", "three");
        h.remote.onUpload = () -> {
            throw new OutOfMemoryError("finto");
        };

        var error = assertThrows(it.vitalegi.pathfinder.ingestion.ingest.Uploads.UploadsFailedException.class, () -> h.prepare(true));
        assertTrue(error.getMessage().contains("finto"), error.getMessage());
    }

    @Test
    void secondRun_skipsUnchangedFilesWithoutReadingThem() throws Exception {
        h.photo("Valmalenco/IMG_1.HEIC", "one");
        h.photo("Valmalenco/IMG_2.HEIC", "two");
        h.prepare(true);
        h.reopen();
        h.hasher.hashed.clear();
        int calls = h.tools.calls.size();

        var summary = h.prepare(true);

        assertEquals(2, summary.skipped);
        assertTrue(h.hasher.hashed.isEmpty(), "nessun file aperto: con OneDrive non verrebbe scaricato");
        assertEquals(calls, h.tools.calls.size());
    }

    @Test
    void pendingFromAPreviousRun_isUploadedAtStartEvenWithoutNewFiles() throws Exception {
        h.photo("IMG_1.HEIC", "one");
        h.prepare(false);

        var summary = h.prepare(true);

        assertEquals(0, summary.worked);
        assertEquals(1, summary.uploaded);
        assertEquals(Status.UPLOADED, state("IMG_1.HEIC").status());
        assertEquals(1, h.api.payloads.size());
    }

    @Test
    void withoutUpload_filesStayPreparedForIngestionMain() throws Exception {
        h.photo("IMG_1.HEIC", "one");
        var summary = h.prepare(false);
        assertEquals(1, summary.prepared);
        assertEquals(Status.PREPARED, state("IMG_1.HEIC").status());
        assertTrue(h.remote.files.isEmpty());
    }

    @Test
    void touchedFile_sameContent_isNotRegenerated() throws Exception {
        Path p = h.photo("Valmalenco/IMG_1.HEIC", "one");
        h.prepare(true);
        Files.setLastModifiedTime(p, FileTime.fromMillis(1_800_000_000_000L));
        int generations = h.tools.generationCalls();
        int payloads = h.api.payloads.size();

        var summary = h.prepare(true);

        assertEquals(1, summary.reused);
        assertEquals(generations, h.tools.generationCalls());
        assertEquals(payloads, h.api.payloads.size(), "album invariati: niente nuovo invio");
        assertEquals(1_800_000_000_000L, state("Valmalenco/IMG_1.HEIC").lastModified());
        assertEquals(Status.UPLOADED, state("Valmalenco/IMG_1.HEIC").status());
    }

    @Test
    void movedFile_reusesAssetsAndResendsOnlyTheManifest() throws Exception {
        Path p = h.photo("Valmalenco/IMG_1.HEIC", "one");
        h.prepare(true);
        Path moved = h.src.resolve("Estate 2025/IMG_1.HEIC");
        Files.createDirectories(moved.getParent());
        Files.move(p, moved);
        int generations = h.tools.generationCalls();
        int uploads = h.remote.uploads;

        var summary = h.prepare(true);

        assertEquals(1, summary.reused);
        assertEquals(generations, h.tools.generationCalls());
        assertEquals(uploads, h.remote.uploads, "asset già sul server: nessun nuovo upload SFTP");
        assertEquals(2, h.api.payloads.size());
        var payload = h.api.payloads.getLast();
        assertEquals("Estate 2025/IMG_1.HEIC", payload.get("sourceFile").asText());
        assertEquals("Estate 2025", payload.get("tags").get(0).get("value").asText());
        assertEquals(Status.UPLOADED, state("Estate 2025/IMG_1.HEIC").status());
    }

    @Test
    void duplicateInTwoFolders_mergesAlbums() throws Exception {
        h.photo("Valmalenco/IMG_1.HEIC", "same");
        h.photo("Montagna/IMG_1 copia.HEIC", "same");

        h.prepare(true);

        var tags = ManifestIo.read(h.out, state("Valmalenco/IMG_1.HEIC").sha256()).tags();
        assertEquals(List.of("Montagna", "Valmalenco"), tags.stream().filter(t -> t.name().equals("Album")).map(t -> t.value()).toList());
        assertEquals(state("Valmalenco/IMG_1.HEIC").sha256(), state("Montagna/IMG_1 copia.HEIC").sha256());
        assertEquals(3, h.tools.generationCalls(), "miniature e preview generate una sola volta");
    }

    @Test
    void versionBump_schedulesOldAssetsForCleanup() throws Exception {
        Path p = h.photo("IMG_1.HEIC", "one");
        h.prepare(true);
        // simula un file elaborato con la v3
        var current = state("IMG_1.HEIC");
        var tree = ManifestIo.readTree(h.out, current.sha256());
        tree.withArray("mediaAssets").forEach(a -> ((com.fasterxml.jackson.databind.node.ObjectNode) a) //
                .put("storagePath", a.get("storagePath").asText().replace("v4/", "v3/")));
        Files.writeString(ManifestIo.path(h.out, current.sha256()), tree.toString());
        h.state.put(new StateRecord(current.path(), current.size(), current.lastModified(), current.sha256(), 3, Status.UPLOADED, true, "t", null));

        var summary = h.prepare(true);

        assertEquals(1, summary.prepared);
        assertEquals(4, h.cleanup.entries().size());
        assertTrue(h.cleanup.entries().stream().allMatch(e -> e.storagePath().startsWith("v3/") && e.fromVersion() == 3));
        assertEquals(4, h.ingestion().cleanupOrphans(), "il nuovo upload è riuscito: i vecchi asset si possono eliminare");
        assertTrue(h.cleanup.entries().isEmpty());
        assertTrue(Files.exists(p));
    }

    @Test
    void prepFailed_isRetriedOnlyOnRequest() throws Exception {
        h.photo("broken.jpg", "x");
        h.tools.failingFileNames.add("broken.jpg");
        assertEquals(1, h.prepare(true).failed);
        assertEquals(Status.PREP_FAILED, state("broken.jpg").status());
        assertTrue(state("broken.jpg").message().contains("asset:THUMB_SMALL"));

        assertEquals(1, h.prepare(true).skipped);

        h.tools.failingFileNames.clear();
        var retry = h.preparation(true).run(h.scan(), null, true);
        assertEquals(1, retry.prepared);
        assertEquals(Status.UPLOADED, state("broken.jpg").status());
    }

    @Test
    void incompleteManifest_isNeverOverwritten() throws Exception {
        Path p = h.photo("IMG_1.jpg", "one");
        h.tools.exifByFileName.put("IMG_1.jpg", it.vitalegi.pathfinder.ingestion.testutil.FakeMediaTools.exif(null, "10x10", 1));
        assertEquals(1, h.prepare(true).incomplete);
        String sha = state("IMG_1.jpg").sha256();
        Path manifest = ManifestIo.path(h.out, sha);
        String edited = Files.readString(manifest).replace("\"takenAt\" : null", "\"takenAt\" : \"2020-01-01T00:00:00+00:00\"");
        Files.writeString(manifest, edited);
        Files.setLastModifiedTime(p, FileTime.fromMillis(1_800_000_000_000L));

        assertEquals(1, h.prepare(true).incomplete);
        assertEquals(edited, Files.readString(manifest));
        assertTrue(h.api.payloads.isEmpty());
    }

    @Test
    void limit_countsOnlyFilesThatNeedWork() throws Exception {
        // ordine di elaborazione: c, b, a (dall'ultimo path al primo)
        h.photo("c/IMG_1.HEIC", "1");
        h.prepare(false);
        h.photo("b/IMG_2.HEIC", "2");
        h.photo("a/IMG_3.HEIC", "3");

        var summary = h.preparation(false).run(h.scan(), 1, false);

        assertEquals(1, summary.skipped);
        assertEquals(1, summary.prepared);
        assertFalse(h.state.get("a/IMG_3.HEIC").isPresent());
    }

    @Test
    void uploadFailure_isRecordedAndRetriedByIngestion() throws Exception {
        h.photo("IMG_1.HEIC", "one");
        h.api.response = new it.vitalegi.pathfinder.ingestion.ingest.IngestApi.Response(false, "HTTP 500: boom");

        var summary = h.prepare(true);

        assertEquals(1, summary.uploadFailed);
        assertEquals(Status.UPLOAD_FAILED, state("IMG_1.HEIC").status());
        assertEquals("HTTP 500: boom", state("IMG_1.HEIC").message());
        assertTrue(h.remote.files.isEmpty(), "asset rimossi dopo il fallimento");

        h.api.response = new it.vitalegi.pathfinder.ingestion.ingest.IngestApi.Response(true, null);
        var ingestion = h.ingestion();
        assertEquals(1, ingestion.run(ingestion.pendingSha256(), null).uploaded());
        assertEquals(Status.UPLOADED, state("IMG_1.HEIC").status());
    }

    @Test
    void cleanupEntries_forCurrentVersionAreDropped() throws Exception {
        h.cleanup.addAll(List.of(new CleanupEntry("x", "v4/preview/x.jpg", 3, "t")));
        assertEquals(0, h.ingestion().cleanupOrphans());
        assertTrue(h.cleanup.entries().isEmpty());
        assertTrue(h.remote.deleted.isEmpty());
    }
}
