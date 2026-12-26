package it.vitalegi.pathfinder.ingestion.prep;

import it.vitalegi.pathfinder.ingestion.media.Dimensions;
import it.vitalegi.pathfinder.ingestion.state.Status;
import it.vitalegi.pathfinder.ingestion.testutil.FakeMediaTools;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PreparerTest {

    @TempDir
    Path src;
    @TempDir
    Path out;

    private SourceFile file(String relative, String content) throws Exception {
        Path p = src.resolve(relative);
        Files.createDirectories(p.getParent());
        Files.writeString(p, content);
        return new SourceFile(p, relative, Files.size(p), 1000L);
    }

    @Test
    void prepare_portraitPhoto_allAssetsOrientedAndReady() throws Exception {
        var tools = new FakeMediaTools();
        tools.exifByFileName.put("IMG_6998.HEIC", FakeMediaTools.exif("2025:07:12 18:42:00", "4032 3024", 6));
        var source = file("Valmalenco/IMG_6998.HEIC", "heic");

        var result = new Preparer(tools, out).prepare(source, "sha1", List.of("Valmalenco"));
        var m = result.manifest();

        assertEquals(Status.PREPARED, result.status());
        assertTrue(m.readyForIngestion());
        assertEquals(List.of(6, 6, 6), tools.orientations, "l'Orientation arriva alla generazione delle miniature");
        assertEquals(List.of("v4/thumb_small/sha1.jpg", "v4/thumb_large/sha1.jpg", "v4/preview/sha1.jpg", "v4/original/sha1.heic"), //
                m.mediaAssets().stream().map(a -> a.storagePath()).toList());
        var preview = m.mediaAssets().get(2);
        assertEquals(List.of(900, 1200), List.of(preview.width(), preview.height()));
        assertEquals(List.of(3024, 4032), List.of(m.width(), m.height()), "originale verticale come la preview");
        assertEquals("image/heic", m.contentType());
        assertEquals(4L, m.fileSize());
        assertEquals("2025-07-12T18:42:00+02:00", m.takenAt());
        assertEquals(46.28912, m.gpsLatitude());
        assertEquals("Album", m.tags().getFirst().name());
        assertTrue(m.tags().stream().anyMatch(t -> t.name().equals("fNumber") && t.value().equals("1.78")));
        assertTrue(Files.exists(out.resolve("v4/preview/sha1.jpg")));
        assertTrue(m.failures().isEmpty());
    }

    @Test
    void prepare_gpsZeroZero_hasNoPosition() throws Exception {
        // Alcune fotocamere (es. Pixel) scrivono GPS 0/0 quando non hanno il segnale
        var tools = new FakeMediaTools();
        var exif = FakeMediaTools.exif("2024:06:16 19:31:00", "3024x4032", 1);
        exif.put("GPSLatitude", 0.0);
        exif.put("GPSLongitude", 0.0);
        exif.put("GPSAltitude", 0.0);
        tools.exifByFileName.put("PXL_1.jpg", exif);

        var m = new Preparer(tools, out).prepare(file("PXL_1.jpg", "jpg"), "sha9", List.of()).manifest();

        assertNull(m.gpsLatitude());
        assertNull(m.gpsLongitude());
        assertNull(m.gpsAltitude());
    }

    @Test
    void prepare_missingDate_isIncompleteButAssetsAreWritten() throws Exception {
        var tools = new FakeMediaTools();
        tools.exifByFileName.put("IMG_1.jpg", FakeMediaTools.exif(null, "4000x3000", 1));

        var result = new Preparer(tools, out).prepare(file("IMG_1.jpg", "jpg"), "sha2", List.of());

        assertEquals(Status.INCOMPLETE, result.status());
        assertFalse(result.manifest().readyForIngestion());
        assertNull(result.manifest().takenAt());
        assertEquals("takenAt", result.manifest().failures().getFirst().stage());
        assertEquals(4, result.manifest().mediaAssets().size());
    }

    @Test
    void prepare_assetGenerationFails_isPrepFailed() throws Exception {
        var tools = new FakeMediaTools();
        tools.exifByFileName.put("broken.jpg", FakeMediaTools.exif("2025:07:12 18:42:00", "10x10", 1));
        tools.failingFileNames.add("broken.jpg");

        var result = new Preparer(tools, out).prepare(file("broken.jpg", "x"), "sha3", List.of());

        assertEquals(Status.PREP_FAILED, result.status());
        assertFalse(result.manifest().readyForIngestion());
        assertEquals(List.of("asset:THUMB_SMALL", "asset:THUMB_LARGE", "asset:PREVIEW"), //
                result.manifest().failures().stream().map(f -> f.stage()).toList());
    }

    @Test
    void prepare_video_framesForThumbsAndMp4Preview() throws Exception {
        var tools = new FakeMediaTools();
        tools.exifByFileName.put("IMG_7010.MOV", FakeMediaTools.exif("2025:07:12 18:42:00", null, null));
        tools.videoDimsByFileName.put("IMG_7010.MOV", new Dimensions(1080, 1920));
        tools.durationByFileName.put("IMG_7010.MOV", 42.4);

        var m = new Preparer(tools, out).prepare(file("IMG_7010.MOV", "mov"), "sha4", List.of()).manifest();

        assertEquals("VIDEO", m.mediaType());
        assertEquals(42_400, m.durationMilliseconds());
        assertEquals(List.of("IMAGE", "IMAGE", "VIDEO", "VIDEO"), m.mediaAssets().stream().map(a -> a.assetKind()).toList());
        assertEquals("v4/preview/sha4.mp4", m.mediaAssets().get(2).storagePath());
        assertEquals("video/quicktime", m.contentType());
        assertEquals(List.of(1080, 1920), List.of(m.width(), m.height()));
        assertTrue(tools.calls.contains("makeFrame IMG_7010.MOV 300"));
        assertTrue(tools.calls.contains("makeVideo IMG_7010.MOV 1200"));
    }

    @Test
    void originalImageDimensions_withoutPreviewUsesExifOrientation() {
        var exif = FakeMediaTools.exif(null, "4032 3024", 8);
        assertEquals(new Dimensions(3024, 4032), Preparer.originalImageDimensions(exif, null));
        assertEquals(new Dimensions(6000, 4000), Preparer.parseImageSize("6000x4000"));
        assertNull(Preparer.parseImageSize("boh"));
    }
}
