package it.vitalegi.pathfinder.ingestion.media;

import it.vitalegi.pathfinder.ingestion.process.ProcessRunner.Result;
import it.vitalegi.pathfinder.ingestion.testutil.RecordingProcessRunner;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ExternalMediaToolsTest {

    @Test
    void exif_buildsExiftoolCommandAndReturnsFirstObject() {
        var runner = new RecordingProcessRunner(cmd -> new Result(0, "[{\"SourceFile\":\"x\",\"Orientation\":6,\"ImageSize\":\"4032 3024\"}]", ""));
        var exif = new ExternalMediaTools(runner).exif(Path.of("a b.heic"));
        assertEquals(6, exif.get("Orientation").asInt());
        List<String> cmd = runner.commands.getFirst();
        assertEquals(List.of("exiftool", "-j", "-n"), cmd.subList(0, 3));
        assertTrue(cmd.contains("-Orientation"));
        assertEquals("a b.heic", cmd.getLast(), "il path è un argomento unico, senza shell");
    }

    @Test
    void exif_invalidOutput_returnsEmptyObject() {
        var tools = new ExternalMediaTools(new RecordingProcessRunner(cmd -> new Result(1, "Error: file not found", "")));
        assertTrue(tools.exif(Path.of("x.jpg")).isEmpty());
    }

    @Test
    void parseVideoDimensions_appliesRotation() {
        assertEquals(new Dimensions(1080, 1920), ExternalMediaTools.parseVideoDimensions( //
                "{\"streams\":[{\"width\":1920,\"height\":1080,\"side_data_list\":[{\"rotation\":-90}]}]}"));
        assertEquals(new Dimensions(1080, 1920), ExternalMediaTools.parseVideoDimensions( //
                "{\"streams\":[{\"width\":1920,\"height\":1080,\"tags\":{\"rotate\":\"270\"}}]}"));
        assertEquals(new Dimensions(1920, 1080), ExternalMediaTools.parseVideoDimensions( //
                "{\"streams\":[{\"width\":1920,\"height\":1080,\"side_data_list\":[{\"rotation\":180}]}]}"));
        assertNull(ExternalMediaTools.parseVideoDimensions("{\"streams\":[]}"));
        assertNull(ExternalMediaTools.parseVideoDimensions("not json"));
    }

    @Test
    void makeImageAsset_autoOrientsAndNeverUpscales(@TempDir Path dir) {
        Path out = dir.resolve("out.jpg");
        var runner = new RecordingProcessRunner(cmd -> {
            write(Path.of(cmd.getLast()));
            return new Result(0, "", "");
        });
        var outcome = new ExternalMediaTools(runner).makeImageAsset(Path.of("IMG_1.HEIC"), out, 300, 6);
        assertTrue(outcome.ok());
        assertEquals(List.of("magick", "IMG_1.HEIC[0]", "-auto-orient", "-strip", "-resize", "300x300>", "-quality", "90", out.toString()), runner.commands.getFirst());
    }

    @Test
    void makeImageAsset_fallsBackToEmbeddedPreviewWithSourceOrientation(@TempDir Path dir) {
        Path out = dir.resolve("out.jpg");
        var runner = new RecordingProcessRunner(cmd -> {
            if (cmd.getFirst().equals("magick") && cmd.get(1).endsWith("[0]")) {
                return new Result(1, "", "no decode delegate for this image format `ARW'");
            }
            if (cmd.getFirst().equals("exiftool") && cmd.contains("-JpgFromRaw")) {
                write(out);
            }
            return new Result(0, "", "");
        });
        var outcome = new ExternalMediaTools(runner).makeImageAsset(Path.of("DSC_1.ARW"), out, 600, 8);
        assertTrue(outcome.ok(), outcome.error());
        assertEquals(List.of("exiftool", "-b", "-PreviewImage", "-W", out.toString(), "DSC_1.ARW"), runner.commands.get(1));
        List<String> resize = runner.commands.getLast();
        assertEquals(List.of("magick", out.toString(), "-orient", "LeftBottom", "-auto-orient"), resize.subList(0, 5));
    }

    @Test
    void makeImageAsset_allMethodsFail_reportsImageMagickError(@TempDir Path dir) {
        var tools = new ExternalMediaTools(new RecordingProcessRunner(cmd -> new Result(1, "", "corrupt image")));
        var outcome = tools.makeImageAsset(Path.of("x.jpg"), dir.resolve("out.jpg"), 300, null);
        assertFalse(outcome.ok());
        assertTrue(outcome.error().contains("corrupt image"));
        assertFalse(Files.exists(dir.resolve("out.jpg")));
    }

    @Test
    void videoCommands_seekAndScale(@TempDir Path dir) {
        var runner = new RecordingProcessRunner(cmd -> {
            write(Path.of(cmd.getLast()));
            return new Result(0, "", "");
        });
        var tools = new ExternalMediaTools(runner);
        assertTrue(tools.makeVideoFrame(Path.of("v.mov"), dir.resolve("f.jpg"), 12.0, 300).ok());
        assertTrue(tools.makeVideoFrame(Path.of("v.mov"), dir.resolve("g.jpg"), 3.0, 300).ok());
        assertTrue(tools.makeVideoScaled(Path.of("v.mov"), dir.resolve("p.mp4"), 1200).ok());
        assertTrue(runner.commands.get(0).containsAll(List.of("-ss", "00:00:05", "-frames:v", "1")));
        assertTrue(runner.commands.get(1).contains("00:00:00"));
        assertTrue(runner.commands.get(2).containsAll(List.of(ExternalMediaTools.scaleFilter(1200), "+faststart")));
        // primo video e prima traccia audio (se c'è), mai l'audio spaziale degli iPhone
        var scaled = runner.commands.get(2);
        assertEquals(List.of("-map", "0:v:0", "-map", "0:a:0?"), scaled.subList(scaled.indexOf("-map"), scaled.indexOf("-map") + 4));
        assertEquals("scale=1200:1200:force_original_aspect_ratio=decrease:force_divisible_by=2", ExternalMediaTools.scaleFilter(1200));
    }

    @Test
    void dimensions_orientedLike() {
        var landscape = new Dimensions(4032, 3024);
        assertEquals(new Dimensions(3024, 4032), landscape.orientedLike(new Dimensions(900, 1200)));
        assertEquals(landscape, landscape.orientedLike(new Dimensions(1200, 900)));
        assertEquals(landscape, landscape.orientedLike(null));
    }

    private static void write(Path path) {
        try {
            Files.writeString(path, "jpeg");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
