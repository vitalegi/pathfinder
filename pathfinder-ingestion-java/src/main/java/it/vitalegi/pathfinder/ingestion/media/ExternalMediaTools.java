package it.vitalegi.pathfinder.ingestion.media;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import it.vitalegi.pathfinder.ingestion.Json;
import it.vitalegi.pathfinder.ingestion.Pipeline;
import it.vitalegi.pathfinder.ingestion.process.ProcessRunner;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/** Implementazione con i tool esterni (devono essere nel PATH). */
public class ExternalMediaTools implements MediaTools {

    /** Nomi ImageMagick per i valori EXIF Orientation 1-8, usati con -orient sulle anteprime estratte. */
    static final Map<Integer, String> ORIENT_NAMES = Map.of( //
            1, "TopLeft", 2, "TopRight", 3, "BottomRight", 4, "BottomLeft", //
            5, "LeftTop", 6, "RightTop", 7, "RightBottom", 8, "LeftBottom");

    private static final List<String> EMBEDDED_PREVIEW_TAGS = List.of("PreviewImage", "JpgFromRaw", "ThumbnailImage");

    private final ProcessRunner runner;

    public ExternalMediaTools(ProcessRunner runner) {
        this.runner = runner;
    }

    @Override
    public ObjectNode exif(Path source) {
        List<String> cmd = new ArrayList<>(List.of("exiftool", "-j", "-n", "-api", "QuickTimeUTC=1"));
        Pipeline.EXIFTOOL_TAGS.forEach(tag -> cmd.add("-" + tag));
        cmd.add(source.toString());
        var result = runner.run(cmd);
        try {
            JsonNode node = Json.MAPPER.readTree(result.stdout());
            if (node != null && node.isArray() && !node.isEmpty() && node.get(0).isObject()) {
                return (ObjectNode) node.get(0);
            }
        } catch (IOException e) {
            // output non JSON: nessun metadato
        }
        return Json.MAPPER.createObjectNode();
    }

    @Override
    public Double durationSeconds(Path video) {
        var result = runner.run(List.of("ffprobe", "-v", "error", "-show_entries", "format=duration", //
                "-of", "default=noprint_wrappers=1:nokey=1", video.toString()));
        try {
            return Double.parseDouble(result.stdout().strip());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    @Override
    public Dimensions videoDimensions(Path video) {
        var result = runner.run(List.of("ffprobe", "-v", "error", "-select_streams", "v:0", //
                "-show_entries", "stream=width,height:stream_side_data=rotation:stream_tags=rotate", //
                "-of", "json", video.toString()));
        return parseVideoDimensions(result.stdout());
    }

    /** Larghezza/altezza del primo stream video, scambiate se il video è ruotato di 90°/270°. */
    static Dimensions parseVideoDimensions(String ffprobeJson) {
        try {
            JsonNode stream = Json.MAPPER.readTree(ffprobeJson).path("streams").path(0);
            if (!stream.path("width").isNumber() || !stream.path("height").isNumber()) {
                return null;
            }
            var dims = new Dimensions(stream.get("width").asInt(), stream.get("height").asInt());
            Double rotation = null;
            JsonNode rotateTag = stream.path("tags").path("rotate");
            if (!rotateTag.isMissingNode()) {
                rotation = parseDouble(rotateTag.asText());
            }
            for (JsonNode sideData : stream.path("side_data_list")) {
                if (sideData.has("rotation")) {
                    rotation = parseDouble(sideData.get("rotation").asText());
                }
            }
            if (rotation != null && Math.abs(rotation.intValue()) % 180 == 90) {
                return dims.swapped();
            }
            return dims;
        } catch (IOException e) {
            return null;
        }
    }

    @Override
    public Dimensions imageDimensions(Path image) {
        try (ImageInputStream in = ImageIO.createImageInputStream(image.toFile())) {
            if (in == null) {
                return null;
            }
            Iterator<ImageReader> readers = ImageIO.getImageReaders(in);
            if (!readers.hasNext()) {
                return null;
            }
            ImageReader reader = readers.next();
            try {
                reader.setInput(in);
                return new Dimensions(reader.getWidth(0), reader.getHeight(0));
            } finally {
                reader.dispose();
            }
        } catch (IOException e) {
            return null;
        }
    }

    @Override
    public ToolOutcome makeImageAsset(Path source, Path out, int size, Integer orientation) {
        deleteQuietly(out);
        // [0]: solo l'immagine principale (HEIC/TIFF possono contenerne più d'una, e ImageMagick
        // scriverebbe out-0.jpg, out-1.jpg...). -auto-orient applica l'EXIF Orientation ai pixel:
        // l'asset viene salvato senza EXIF (-strip), quindi il verso va fissato qui.
        var result = runner.run(resizeCommand(source + "[0]", null, out, size));
        if (isNonEmpty(out)) {
            return ToolOutcome.success();
        }
        String lastError = "ImageMagick: " + abbreviate(result.stderr());

        // Ripiego per i RAW che ImageMagick non sa decodificare: anteprima JPEG incorporata nel file.
        for (String tag : EMBEDDED_PREVIEW_TAGS) {
            deleteQuietly(out);
            runner.run(List.of("exiftool", "-b", "-" + tag, "-W", out.toString(), source.toString()));
            if (!isNonEmpty(out)) {
                continue;
            }
            // le anteprime incorporate di solito non hanno l'Orientation: si usa quella del sorgente
            var resize = runner.run(resizeCommand(out.toString(), ORIENT_NAMES.get(orientation), out, size));
            if (resize.ok() && isNonEmpty(out)) {
                return ToolOutcome.success();
            }
            lastError = "ImageMagick (anteprima " + tag + "): " + abbreviate(resize.stderr());
        }
        deleteQuietly(out);
        return ToolOutcome.failure(lastError);
    }

    static List<String> resizeCommand(String input, String orient, Path out, int size) {
        List<String> cmd = new ArrayList<>(List.of("magick", input));
        if (orient != null) {
            cmd.addAll(List.of("-orient", orient));
        }
        // ">" = riduce soltanto, non ingrandisce le immagini più piccole
        cmd.addAll(List.of("-auto-orient", "-strip", "-resize", size + "x" + size + ">", "-quality", "90", out.toString()));
        return cmd;
    }

    @Override
    public ToolOutcome makeVideoFrame(Path source, Path out, Double durationSeconds, int size) {
        deleteQuietly(out);
        String seek = durationSeconds != null && durationSeconds >= 5.1 ? "00:00:05" : "00:00:00";
        var result = runner.run(List.of("ffmpeg", "-v", "error", "-y", "-ss", seek, "-i", source.toString(), //
                "-vf", scaleFilter(size), "-frames:v", "1", "-update", "1", out.toString()));
        return isNonEmpty(out) ? ToolOutcome.success() : ToolOutcome.failure("ffmpeg: " + abbreviate(result.stderr()));
    }

    @Override
    public ToolOutcome makeVideoScaled(Path source, Path out, int size) {
        deleteQuietly(out);
        // ffmpeg applica da solo la rotazione dei metadati; faststart sposta l'indice in testa
        // così il browser può iniziare la riproduzione prima di aver scaricato tutto il file.
        // -map: primo video e prima traccia audio, se c'è. Gli iPhone recenti hanno anche l'audio spaziale APAC a
        // 4 canali, "default" come l'AAC stereo: senza -map ffmpeg sceglie quello (più canali) e fallisce, perché non
        // sa decodificarlo ("no decoder found for: none"). Restano fuori anche le tracce di metadati.
        var result = runner.run(List.of("ffmpeg", "-v", "error", "-y", "-i", source.toString(), //
                "-map", "0:v:0", "-map", "0:a:0?", "-vf", scaleFilter(size), "-movflags", "+faststart", out.toString()));
        return isNonEmpty(out) ? ToolOutcome.success() : ToolOutcome.failure("ffmpeg: " + abbreviate(result.stderr()));
    }

    static String scaleFilter(int size) {
        return "scale=" + size + ":" + size + ":force_original_aspect_ratio=decrease:force_divisible_by=2";
    }

    private static Double parseDouble(String value) {
        try {
            return Double.parseDouble(value);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static boolean isNonEmpty(Path path) {
        try {
            return Files.isRegularFile(path) && Files.size(path) > 0;
        } catch (IOException e) {
            return false;
        }
    }

    private static void deleteQuietly(Path path) {
        try {
            Files.deleteIfExists(path);
        } catch (IOException e) {
            // il tool fallirà comunque in modo esplicito
        }
    }

    private static String abbreviate(String text) {
        String t = text == null ? "" : text.strip();
        return t.length() > 300 ? t.substring(0, 300) : t;
    }
}
