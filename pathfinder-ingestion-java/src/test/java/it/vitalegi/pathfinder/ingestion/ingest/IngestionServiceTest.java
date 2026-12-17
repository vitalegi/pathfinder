package it.vitalegi.pathfinder.ingestion.ingest;

import it.vitalegi.pathfinder.ingestion.manifest.ManifestIo;
import it.vitalegi.pathfinder.ingestion.state.Status;
import it.vitalegi.pathfinder.ingestion.testutil.FakeMediaTools;
import it.vitalegi.pathfinder.ingestion.testutil.Harness;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class IngestionServiceTest {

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

    private String sha(String path) {
        return h.state.get(path).orElseThrow().sha256();
    }

    @Test
    void ingest_uploadsAssetsThenSendsManifestWithoutInternalFields() throws Exception {
        Path source = h.photo("Valmalenco/IMG_1.HEIC", "one");
        h.prepare(false);
        String sha = sha("Valmalenco/IMG_1.HEIC");
        var service = h.ingestion();

        var summary = service.run(service.pendingSha256(), null);

        assertEquals(1, summary.uploaded());
        assertEquals(List.of("/media/v4/thumb_small/" + sha + ".jpg", "/media/v4/thumb_large/" + sha + ".jpg", //
                "/media/v4/preview/" + sha + ".jpg", "/media/v4/original/" + sha + ".heic"), List.copyOf(h.remote.files.keySet()));
        assertEquals(source, h.remote.files.get("/media/v4/original/" + sha + ".heic"), "l'originale si legge dalla cartella sorgente");
        var payload = h.api.payloads.getFirst();
        payload.fieldNames().forEachRemaining(n -> assertFalse(n.startsWith("_"), n));
        assertEquals(sha, payload.get("sha256").asText());
        assertEquals(Status.UPLOADED, h.state.get("Valmalenco/IMG_1.HEIC").orElseThrow().status());
        assertTrue(service.pendingSha256().isEmpty());
    }

    @Test
    void ingest_sftpFailureMidway_rollsBackUploadedAssets() throws Exception {
        h.photo("IMG_1.HEIC", "one");
        h.prepare(false);
        h.remote.failOnUpload = 3;

        var summary = h.ingestion().run(h.ingestion().pendingSha256(), null);

        assertEquals(1, summary.failed());
        assertTrue(h.remote.files.isEmpty());
        assertEquals(2, h.remote.deleted.size());
        assertTrue(h.api.payloads.isEmpty(), "l'API non viene chiamata se l'upload fallisce");
        var r = h.state.get("IMG_1.HEIC").orElseThrow();
        assertEquals(Status.UPLOAD_FAILED, r.status());
        assertTrue(r.message().contains("connection reset"));
    }

    @Test
    void ingest_missingLocalAsset_failsWithoutCallingApi() throws Exception {
        h.photo("IMG_1.HEIC", "one");
        h.prepare(false);
        Files.delete(h.out.resolve("v4/preview/" + sha("IMG_1.HEIC") + ".jpg"));

        assertEquals(1, h.ingestion().run(List.of(sha("IMG_1.HEIC")), null).failed());
        assertTrue(h.state.get("IMG_1.HEIC").orElseThrow().message().startsWith("asset mancante su disco"));
        assertTrue(h.api.payloads.isEmpty());
    }

    @Test
    void ingest_incompleteManifest_waitsForManualFix() throws Exception {
        h.photo("IMG_1.jpg", "one");
        h.tools.exifByFileName.put("IMG_1.jpg", FakeMediaTools.exif(null, "10x10", 1));
        h.prepare(false);
        String sha = sha("IMG_1.jpg");
        var service = h.ingestion();

        assertEquals(1, service.run(service.pendingSha256(), null).notReady());
        assertTrue(h.remote.files.isEmpty());

        var tree = ManifestIo.readTree(h.out, sha);
        tree.put("takenAt", "2020-01-01T00:00:00+00:00");
        tree.put("_readyForIngestion", true);
        Files.writeString(ManifestIo.path(h.out, sha), tree.toPrettyString());

        assertEquals(1, service.run(service.pendingSha256(), null).uploaded());
        assertEquals("2020-01-01T00:00:00+00:00", h.api.payloads.getFirst().get("takenAt").asText());
        assertEquals(Status.UPLOADED, h.state.get("IMG_1.jpg").orElseThrow().status());
    }

    @Test
    void ingest_malformedManifest_isReportedAndOtherMediaContinue() throws Exception {
        h.photo("a/IMG_1.HEIC", "one");
        h.photo("b/IMG_2.HEIC", "two");
        h.prepare(false);
        Files.writeString(ManifestIo.path(h.out, sha("a/IMG_1.HEIC")), "{ rotto");
        var service = h.ingestion();

        var summary = service.run(service.pendingSha256(), null);

        assertEquals(1, summary.failed());
        assertEquals(1, summary.uploaded());
        assertTrue(h.state.get("a/IMG_1.HEIC").orElseThrow().message().startsWith("manifest mancante o non valido"));
    }

    @Test
    void run_measuresUploadTime() throws Exception {
        h.photo("IMG_1.HEIC", "one");
        h.prepare(false);
        h.remote.onUpload = () -> h.ticker.advance(java.time.Duration.ofSeconds(3));
        var service = h.ingestion();

        var summary = service.run(service.pendingSha256(), null);

        assertEquals(java.time.Duration.ofSeconds(12).toNanos(), summary.uploadNanos());
    }

    @Test
    void run_limitAndDeduplicationBySha() throws Exception {
        h.photo("a/IMG_1.HEIC", "same");
        h.photo("b/IMG_1.HEIC", "same");
        h.photo("c/IMG_3.HEIC", "other");
        h.prepare(false);
        var service = h.ingestion();
        assertEquals(2, service.pendingSha256().size(), "due path con lo stesso contenuto sono un solo media");

        assertEquals(1, service.run(service.pendingSha256(), 1).uploaded());
        assertEquals(1, service.pendingSha256().size());
        assertEquals(Status.UPLOADED, h.state.get("a/IMG_1.HEIC").orElseThrow().status());
        assertEquals(Status.UPLOADED, h.state.get("b/IMG_1.HEIC").orElseThrow().status());
    }

    @Test
    void cleanupOrphans_waitsUntilNewVersionIsUploaded() throws Exception {
        h.photo("IMG_1.HEIC", "one");
        h.prepare(false);
        String sha = sha("IMG_1.HEIC");
        h.cleanup.addAll(List.of(new it.vitalegi.pathfinder.ingestion.state.CleanupEntry(sha, "v3/preview/" + sha + ".jpg", 3, "t")));
        var service = h.ingestion();

        assertEquals(0, service.cleanupOrphans(), "la v4 non è ancora caricata: i vecchi asset servono ancora");
        assertEquals(1, h.cleanup.entries().size());

        service.run(service.pendingSha256(), null);
        assertEquals(1, service.cleanupOrphans());
        assertEquals(List.of("/media/v3/preview/" + sha + ".jpg"), h.remote.deleted);
        assertTrue(h.cleanup.entries().isEmpty());
    }

    private List<Path> localAssets(String sha) {
        return List.of(h.out.resolve("v4/thumb_small/" + sha + ".jpg"), h.out.resolve("v4/thumb_large/" + sha + ".jpg"), //
                h.out.resolve("v4/preview/" + sha + ".jpg"));
    }

    @Test
    void ingest_afterSuccessfulUpload_deletesLocalAssetsRightAwayAndKeepsManifest() throws Exception {
        h.photo("Valmalenco/IMG_1.HEIC", "one");
        h.prepare(false);
        String sha = sha("Valmalenco/IMG_1.HEIC");
        localAssets(sha).forEach(p -> assertTrue(Files.isRegularFile(p), "asset generato: " + p));
        var service = h.ingestion();

        service.run(service.pendingSha256(), null);

        localAssets(sha).forEach(p -> assertFalse(Files.exists(p), "asset eliminato dopo l'invio: " + p));
        assertTrue(Files.isRegularFile(ManifestIo.path(h.out, sha)), "il manifest serve ancora (riuso, cleanup)");
    }

    @Test
    void ingest_failedUpload_keepsLocalAssetsForTheRetry() throws Exception {
        h.photo("IMG_1.HEIC", "one");
        h.prepare(false);
        h.remote.failOnUpload = 2;

        h.ingestion().run(h.ingestion().pendingSha256(), null);

        localAssets(sha("IMG_1.HEIC")).forEach(p -> assertTrue(Files.isRegularFile(p), "serve al nuovo tentativo: " + p));
    }

    @Test
    void ingest_apiRejectsManifest_keepsLocalAssets() throws Exception {
        h.photo("IMG_1.HEIC", "one");
        h.prepare(false);
        h.api.response = new IngestApi.Response(false, "HTTP 500");

        h.ingestion().run(h.ingestion().pendingSha256(), null);

        assertEquals(Status.UPLOAD_FAILED, h.state.get("IMG_1.HEIC").orElseThrow().status());
        localAssets(sha("IMG_1.HEIC")).forEach(p -> assertTrue(Files.isRegularFile(p), "serve al nuovo tentativo: " + p));
    }

    /** Asset rimasti su disco da lanci precedenti (caricati prima che si eliminassero subito dopo l'invio). */
    @Test
    void prune_leftoverAssetsOfUploadedMedia_areDeletedAndManifestKept() throws Exception {
        h.photo("Valmalenco/IMG_1.HEIC", "one");
        h.prepare(false);
        String sha = sha("Valmalenco/IMG_1.HEIC");
        var copies = new java.util.HashMap<Path, byte[]>();
        for (Path p : localAssets(sha)) {
            copies.put(p, Files.readAllBytes(p));
        }
        h.ingestion().run(h.ingestion().pendingSha256(), null);
        for (var e : copies.entrySet()) {
            Files.write(e.getKey(), e.getValue());
        }

        int deleted = h.ingestion().pruneUploadedAssets();

        assertEquals(3, deleted);
        localAssets(sha).forEach(p -> assertFalse(Files.exists(p), "asset eliminato: " + p));
        assertTrue(Files.isRegularFile(ManifestIo.path(h.out, sha)), "il manifest serve ancora (riuso, cleanup)");
        assertEquals(0, h.ingestion().pruneUploadedAssets(), "una seconda esecuzione non trova altro");
    }

    @Test
    void prune_notYetUploaded_keepsAssets() throws Exception {
        h.photo("IMG_1.HEIC", "one");
        h.prepare(false);

        int deleted = h.ingestion().pruneUploadedAssets();

        assertEquals(0, deleted);
        localAssets(sha("IMG_1.HEIC")).forEach(p -> assertTrue(Files.isRegularFile(p), "serve ancora per l'upload: " + p));
    }

    @Test
    void prune_failedUpload_keepsAssetsForTheRetry() throws Exception {
        h.photo("IMG_1.HEIC", "one");
        h.prepare(false);
        h.remote.failOnUpload = 1;
        h.ingestion().run(h.ingestion().pendingSha256(), null);
        assertEquals(Status.UPLOAD_FAILED, h.state.get("IMG_1.HEIC").orElseThrow().status());

        int deleted = h.ingestion().pruneUploadedAssets();

        assertEquals(0, deleted);
        localAssets(sha("IMG_1.HEIC")).forEach(p -> assertTrue(Files.isRegularFile(p), p.toString()));
    }

    @Test
    void prune_thenSameContentInAnotherAlbum_sendsOnlyTheUpdatedManifest() throws Exception {
        h.photo("Valmalenco/IMG_1.HEIC", "one");
        h.prepare(true);
        String sha = sha("Valmalenco/IMG_1.HEIC");
        h.ingestion().pruneUploadedAssets();
        int uploadsBefore = h.remote.files.size();

        h.photo("Engadina/IMG_1-copia.HEIC", "one");
        h.prepare(true);

        assertEquals(Status.UPLOADED, h.state.get("Engadina/IMG_1-copia.HEIC").orElseThrow().status());
        assertEquals(uploadsBefore, h.remote.files.size(), "nessun asset ricaricato");
        var albums = h.api.payloads.getLast().toString();
        assertTrue(albums.contains("Valmalenco") && albums.contains("Engadina"), albums);
        assertEquals(sha, h.api.payloads.getLast().get("sha256").asText());
    }
}
