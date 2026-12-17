package it.vitalegi.pathfinder.ingestion.testutil;

import com.fasterxml.jackson.databind.node.ObjectNode;
import it.vitalegi.pathfinder.ingestion.Json;
import it.vitalegi.pathfinder.ingestion.media.Dimensions;
import it.vitalegi.pathfinder.ingestion.media.MediaTools;
import it.vitalegi.pathfinder.ingestion.media.ToolOutcome;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * MediaTools simulato: scrive file finti e calcola dimensioni plausibili (orientate) a partire
 * dall'ImageSize/Orientation dell'EXIF configurato.
 */
public class FakeMediaTools implements MediaTools {

    public final Map<String, ObjectNode> exifByFileName = new HashMap<>();
    public final Map<String, Dimensions> videoDimsByFileName = new HashMap<>();
    public final Map<String, Double> durationByFileName = new HashMap<>();
    public final Set<String> failingFileNames = new HashSet<>();
    public final List<String> calls = new ArrayList<>();
    public final List<Integer> orientations = new ArrayList<>();
    /** Eseguito a ogni miniatura generata, ad esempio per far avanzare il tempo. */
    public Runnable onGenerate = () -> {
    };
    private final Map<Path, Dimensions> generated = new HashMap<>();

    public static ObjectNode exif(String dateTimeOriginal, String imageSize, Integer orientation) {
        ObjectNode node = Json.MAPPER.createObjectNode();
        node.put("SourceFile", "/ignored");
        if (dateTimeOriginal != null) {
            node.put("DateTimeOriginal", dateTimeOriginal);
            node.put("OffsetTimeOriginal", "+02:00");
        }
        if (imageSize != null) {
            node.put("ImageSize", imageSize);
        }
        if (orientation != null) {
            node.put("Orientation", orientation);
        }
        node.put("Make", "Apple");
        node.put("FNumber", 1.78);
        node.put("ISO", 64);
        node.put("GPSLatitude", 46.28912);
        node.put("GPSLongitude", 9.83118);
        return node;
    }

    public int generationCalls() {
        return (int) calls.stream().filter(c -> c.startsWith("make")).count();
    }

    @Override
    public ObjectNode exif(Path source) {
        calls.add("exif " + source.getFileName());
        ObjectNode node = exifByFileName.get(source.getFileName().toString());
        return node == null ? Json.MAPPER.createObjectNode() : node.deepCopy();
    }

    @Override
    public Double durationSeconds(Path video) {
        return durationByFileName.get(video.getFileName().toString());
    }

    @Override
    public Dimensions videoDimensions(Path video) {
        Dimensions out = generated.get(video);
        return out != null ? out : videoDimsByFileName.get(video.getFileName().toString());
    }

    @Override
    public Dimensions imageDimensions(Path image) {
        return generated.get(image);
    }

    @Override
    public ToolOutcome makeImageAsset(Path source, Path out, int size, Integer orientation) {
        calls.add("makeImage " + source.getFileName() + " " + size);
        onGenerate.run();
        orientations.add(orientation);
        if (failingFileNames.contains(source.getFileName().toString())) {
            return ToolOutcome.failure("ImageMagick: no decode delegate");
        }
        ObjectNode exif = exifByFileName.get(source.getFileName().toString());
        Dimensions raw = new Dimensions(4032, 3024);
        if (exif != null && exif.has("ImageSize")) {
            String[] parts = exif.get("ImageSize").asText().split("[x ]");
            raw = new Dimensions(Integer.parseInt(parts[0]), Integer.parseInt(parts[1]));
        }
        if (orientation != null && orientation >= 5) {
            raw = raw.swapped();
        }
        return write(out, fit(raw, size));
    }

    @Override
    public ToolOutcome makeVideoFrame(Path source, Path out, Double durationSeconds, int size) {
        calls.add("makeFrame " + source.getFileName() + " " + size);
        return write(out, fit(videoDimsByFileName.getOrDefault(source.getFileName().toString(), new Dimensions(1920, 1080)), size));
    }

    @Override
    public ToolOutcome makeVideoScaled(Path source, Path out, int size) {
        calls.add("makeVideo " + source.getFileName() + " " + size);
        return write(out, fit(videoDimsByFileName.getOrDefault(source.getFileName().toString(), new Dimensions(1920, 1080)), size));
    }

    private ToolOutcome write(Path out, Dimensions dims) {
        try {
            Files.write(out, ("fake " + dims).getBytes());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        generated.put(out, dims);
        return ToolOutcome.success();
    }

    private static Dimensions fit(Dimensions d, int size) {
        double scale = Math.min(1.0, Math.min((double) size / d.width(), (double) size / d.height()));
        return new Dimensions((int) Math.round(d.width() * scale), (int) Math.round(d.height() * scale));
    }
}
