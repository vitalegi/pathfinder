package it.vitalegi.pathfinder.ingestion.media;

import it.vitalegi.pathfinder.ingestion.prep.Preparer;
import it.vitalegi.pathfinder.ingestion.prep.SourceFile;
import it.vitalegi.pathfinder.ingestion.process.SystemProcessRunner;
import it.vitalegi.pathfinder.ingestion.state.Status;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Prova con exiftool, ImageMagick e ffmpeg veri. Si salta se i tool non sono nel PATH; gira nel
 * container di test (vedi README).
 */
class RealToolsTest {

    private static final SystemProcessRunner RUNNER = new SystemProcessRunner(5);
    private final ExternalMediaTools tools = new ExternalMediaTools(RUNNER);

    @TempDir
    Path dir;

    @BeforeAll
    static void requireTools() {
        for (List<String> probe : List.of(List.of("magick", "-version"), List.of("exiftool", "-ver"), List.of("ffmpeg", "-version"), List.of("ffprobe", "-version"))) {
            assumeTrue(RUNNER.run(probe).ok(), probe.getFirst() + " non disponibile");
        }
    }

    /** Foto 400×200: metà sinistra rossa, destra blu, con l'EXIF Orientation indicato. */
    private Path photo(String name, int orientation) throws Exception {
        BufferedImage img = new BufferedImage(400, 200, BufferedImage.TYPE_INT_RGB);
        var g = img.createGraphics();
        g.setColor(Color.RED);
        g.fillRect(0, 0, 200, 200);
        g.setColor(Color.BLUE);
        g.fillRect(200, 0, 200, 200);
        g.dispose();
        Path file = dir.resolve(name);
        ImageIO.write(img, "jpg", file.toFile());
        var r = RUNNER.run(List.of("exiftool", "-overwrite_original", "-n", "-Orientation=" + orientation, //
                "-DateTimeOriginal=2025:07:12 18:42:00", "-OffsetTimeOriginal=+02:00", file.toString()));
        assertTrue(r.ok(), r.stderr());
        return file;
    }

    private static boolean isRed(int rgb) {
        var c = new Color(rgb);
        return c.getRed() > 200 && c.getBlue() < 60;
    }

    private static boolean isBlue(int rgb) {
        var c = new Color(rgb);
        return c.getBlue() > 200 && c.getRed() < 60;
    }

    @Test
    void makeImageAsset_appliesOrientation6() throws Exception {
        Path source = photo("portrait.jpg", 6);
        Path out = dir.resolve("thumb.jpg");

        var outcome = tools.makeImageAsset(source, out, 300, 6);

        assertTrue(outcome.ok(), outcome.error());
        BufferedImage result = ImageIO.read(out.toFile());
        // ridotta entro 300 e girata di 90° in senso orario: la metà sinistra (rossa) finisce in alto
        assertEquals(150, result.getWidth());
        assertEquals(300, result.getHeight());
        assertTrue(isRed(result.getRGB(75, 30)), "in alto deve esserci il rosso");
        assertTrue(isBlue(result.getRGB(75, 270)), "in basso deve esserci il blu");
        assertEquals("", RUNNER.run(List.of("exiftool", "-s3", "-Orientation", out.toString())).stdout().strip(), "nessun EXIF residuo");
    }

    @Test
    void makeImageAsset_orientation3_isUpsideDown_andNeverUpscaled() throws Exception {
        Path source = photo("upside.jpg", 3);
        Path out = dir.resolve("preview.jpg");

        assertTrue(tools.makeImageAsset(source, out, 1200, 3).ok());

        BufferedImage result = ImageIO.read(out.toFile());
        assertEquals(400, result.getWidth(), "più piccola della preview: non si ingrandisce");
        assertEquals(200, result.getHeight());
        assertTrue(isBlue(result.getRGB(30, 100)), "ruotata di 180°: il blu passa a sinistra");
        assertTrue(isRed(result.getRGB(370, 100)));
    }

    @Test
    void preparer_endToEnd_portraitPhoto() throws Exception {
        Path source = photo("IMG_6998.jpg", 6);
        Path out = Files.createDirectories(dir.resolve("out"));
        var file = new SourceFile(source, "Valmalenco/IMG_6998.jpg", Files.size(source), 0);

        var result = new Preparer(tools, out).prepare(file, "abc", List.of("Valmalenco"));
        var m = result.manifest();

        assertEquals(Status.PREPARED, result.status(), String.valueOf(m.failures()));
        assertEquals("2025-07-12T18:42:00+02:00", m.takenAt());
        assertEquals(List.of(200, 400), List.of(m.width(), m.height()), "dimensioni dell'originale come le vede l'utente");
        assertEquals(List.of(150, 300), List.of(m.mediaAssets().getFirst().width(), m.mediaAssets().getFirst().height()));
        assertTrue(m.tags().stream().anyMatch(t -> t.name().equals("orientation") && t.value().equals("6")));
    }

    @Test
    void video_rotationMetadata_givesPortraitAssets() throws Exception {
        Path raw = dir.resolve("raw.mp4");
        Path video = dir.resolve("VID_1.mp4");
        assertTrue(RUNNER.run(List.of("ffmpeg", "-v", "error", "-f", "lavfi", "-i", "testsrc=size=640x360:rate=25", "-t", "6", //
                "-pix_fmt", "yuv420p", "-y", raw.toString())).ok());
        assertTrue(RUNNER.run(List.of("ffmpeg", "-v", "error", "-display_rotation", "90", "-i", raw.toString(), "-c", "copy", "-y", video.toString())).ok());

        assertEquals(new Dimensions(360, 640), tools.videoDimensions(video));
        Double duration = tools.durationSeconds(video);
        assertEquals(6.0, duration, 0.1);

        Path frame = dir.resolve("frame.jpg");
        assertTrue(tools.makeVideoFrame(video, frame, duration, 300).ok());
        assertEquals(new Dimensions(168, 300), tools.imageDimensions(frame));

        Path preview = dir.resolve("preview.mp4");
        assertTrue(tools.makeVideoScaled(video, preview, 1200).ok());
        var dims = tools.videoDimensions(preview);
        assertTrue(dims.isPortrait(), "preview verticale: " + dims);
    }

    /**
     * iPhone recenti: prima traccia audio AAC stereo, poi l'audio spaziale APAC a 4 canali (che ffmpeg non decodifica),
     * entrambe "default". A parità ffmpeg sceglie la traccia con più canali: la preview deve tenere la prima.
     */
    @Test
    void video_severalAudioTracks_keepsTheFirstOne() throws Exception {
        Path video = dir.resolve("IMG_1.MOV");
        assertTrue(RUNNER.run(List.of("ffmpeg", "-v", "error", "-f", "lavfi", "-i", "testsrc=size=320x240:rate=25", //
                "-f", "lavfi", "-i", "sine=frequency=440:sample_rate=48000", //
                "-f", "lavfi", "-i", "sine=frequency=880:sample_rate=48000", "-t", "2", //
                "-map", "0:v", "-map", "1:a", "-map", "2:a", "-c:v", "libx264", "-pix_fmt", "yuv420p", //
                "-c:a", "aac", "-ac:a:0", "2", "-ac:a:1", "6", //
                "-disposition:a:0", "default", "-disposition:a:1", "default", "-y", video.toString())).ok());

        Path preview = dir.resolve("preview.mp4");
        assertTrue(tools.makeVideoScaled(video, preview, 1200).ok());

        var audio = RUNNER.run(List.of("ffprobe", "-v", "error", "-select_streams", "a", //
                "-show_entries", "stream=channels", "-of", "csv=p=0", preview.toString()));
        assertEquals(List.of("2"), audio.stdout().lines().map(String::strip).toList());
    }

    @Test
    void video_withoutAudio_isConverted() throws Exception {
        Path video = dir.resolve("silent.mp4");
        assertTrue(RUNNER.run(List.of("ffmpeg", "-v", "error", "-f", "lavfi", "-i", "testsrc=size=320x240:rate=25", //
                "-t", "1", "-pix_fmt", "yuv420p", "-y", video.toString())).ok());

        Path preview = dir.resolve("preview.mp4");

        assertTrue(tools.makeVideoScaled(video, preview, 1200).ok());
        assertEquals(new Dimensions(1200, 900), tools.videoDimensions(preview));
    }
}
