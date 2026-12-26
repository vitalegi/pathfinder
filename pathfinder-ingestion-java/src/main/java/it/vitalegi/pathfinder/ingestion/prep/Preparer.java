package it.vitalegi.pathfinder.ingestion.prep;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import it.vitalegi.pathfinder.ingestion.Pipeline;
import it.vitalegi.pathfinder.ingestion.Pipeline.AssetSpec;
import it.vitalegi.pathfinder.ingestion.manifest.Manifest;
import it.vitalegi.pathfinder.ingestion.manifest.Manifest.Asset;
import it.vitalegi.pathfinder.ingestion.manifest.Manifest.Failure;
import it.vitalegi.pathfinder.ingestion.manifest.Manifest.Tag;
import it.vitalegi.pathfinder.ingestion.media.Dimensions;
import it.vitalegi.pathfinder.ingestion.media.MediaTools;
import it.vitalegi.pathfinder.ingestion.media.ToolOutcome;
import it.vitalegi.pathfinder.ingestion.metadata.TagBuilder;
import it.vitalegi.pathfinder.ingestion.metadata.TakenAt;
import it.vitalegi.pathfinder.ingestion.metadata.TakenAtResolver;
import it.vitalegi.pathfinder.ingestion.state.Status;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/** Genera asset e manifest di un singolo file. */
public class Preparer {

    public record Result(Manifest manifest, Status status) {
    }

    private static final Pattern IMAGE_SIZE = Pattern.compile("^(\\d+)[x ](\\d+)$");

    private final MediaTools tools;
    private final Path outputDir;

    public Preparer(MediaTools tools, Path outputDir) {
        this.tools = tools;
        this.outputDir = outputDir;
    }

    public Result prepare(SourceFile source, String sha256, List<String> albums) throws IOException {
        String name = source.fileName();
        boolean isImage = Pipeline.isPhoto(name);
        boolean isVideo = Pipeline.isVideo(name);
        List<Failure> failures = new ArrayList<>();

        ObjectNode exif = tools.exif(source.absolutePath());
        if (exif.isEmpty()) {
            failures.add(new Failure("exif", "exiftool non ha restituito metadati"));
        }

        Double duration = null;
        if (isVideo) {
            duration = tools.durationSeconds(source.absolutePath());
            if (duration == null) {
                failures.add(new Failure("duration", "ffprobe non è riuscito a determinare la durata"));
            }
        }

        TakenAt takenAt = TakenAtResolver.resolve(exif, name);
        if (takenAt == null) {
            failures.add(new Failure("takenAt", "nessuna data trovata in EXIF né nel nome del file"));
        }

        List<Asset> assets = new ArrayList<>();
        Asset preview = null;
        Asset original = null;
        for (AssetSpec spec : AssetSpec.values()) {
            if (spec == AssetSpec.ORIGINAL) {
                original = originalAsset(source, sha256, isVideo, exif, preview);
                assets.add(original);
                checkDimensions(original, spec, failures);
                continue;
            }
            var generated = generate(source, sha256, spec, isImage, isVideo, duration, exif);
            if (generated.asset() == null) {
                failures.add(new Failure("asset:" + spec.name(), generated.error() == null ? "generazione fallita" : generated.error()));
                continue;
            }
            assets.add(generated.asset());
            checkDimensions(generated.asset(), spec, failures);
            if (spec == AssetSpec.PREVIEW) {
                preview = generated.asset();
            }
        }

        List<Tag> tags = new ArrayList<>(TagBuilder.folderTags(albums));
        tags.addAll(TagBuilder.exifTags(exif));

        boolean assetFailed = failures.stream().anyMatch(f -> f.stage().startsWith("asset:"));
        boolean ready = takenAt != null && !assetFailed;
        Status status = assetFailed ? Status.PREP_FAILED : ready ? Status.PREPARED : Status.INCOMPLETE;

        // GPS 0/0: alcune fotocamere (es. Pixel) lo scrivono quando non hanno il segnale, non è una posizione vera
        Double latitude = number(exif, "GPSLatitude");
        Double longitude = number(exif, "GPSLongitude");
        boolean noPosition = latitude != null && longitude != null && latitude == 0 && longitude == 0;

        var manifest = new Manifest( //
                sha256, //
                source.relativePath(), //
                name, //
                isImage ? "IMAGE" : isVideo ? "VIDEO" : null, //
                noPosition ? null : latitude, //
                noPosition ? null : longitude, //
                noPosition ? null : number(exif, "GPSAltitude"), //
                original.width(), //
                original.height(), //
                original.sizeBytes(), //
                duration != null && duration > 0 ? (int) Math.round(duration * 1000) : null, //
                original.contentType(), //
                takenAt == null ? null : takenAt.value(), //
                assets, //
                tags, //
                Pipeline.VERSION, //
                takenAt == null ? null : takenAt.source(), //
                failures, //
                ready);
        return new Result(manifest, status);
    }

    private record Generated(Asset asset, String error) {
    }

    private Generated generate(SourceFile source, String sha256, AssetSpec spec, boolean isImage, boolean isVideo, Double duration, JsonNode exif) throws IOException {
        Path dir = outputDir.resolve("v" + Pipeline.VERSION).resolve(spec.subdir);
        Files.createDirectories(dir);
        Path src = source.absolutePath();
        boolean resultIsVideo = isVideo && spec.keepAsVideo;
        Path out = dir.resolve(sha256 + (resultIsVideo ? ".mp4" : ".jpg"));

        ToolOutcome outcome;
        if (isImage) {
            Integer orientation = exif.path("Orientation").canConvertToInt() ? exif.get("Orientation").asInt() : null;
            outcome = tools.makeImageAsset(src, out, spec.size, orientation);
        } else if (resultIsVideo) {
            outcome = tools.makeVideoScaled(src, out, spec.size);
        } else if (isVideo) {
            outcome = tools.makeVideoFrame(src, out, duration, spec.size);
        } else {
            return new Generated(null, "tipo file non riconosciuto");
        }
        if (!outcome.ok()) {
            return new Generated(null, outcome.error());
        }
        Dimensions dims = resultIsVideo ? tools.videoDimensions(out) : tools.imageDimensions(out);
        var asset = new Asset(spec.name(), resultIsVideo ? "VIDEO" : "IMAGE", //
                dims == null ? null : dims.width(), dims == null ? null : dims.height(), //
                Files.size(out), resultIsVideo ? "video/mp4" : "image/jpeg", //
                "v" + Pipeline.VERSION + "/" + spec.subdir + "/" + out.getFileName());
        return new Generated(asset, null);
    }

    /**
     * ORIGINAL: nessuna copia locale (con centinaia di GB su OneDrive raddoppierebbe lo spazio occupato).
     * L'asset è solo descritto; l'ingestion legge i byte direttamente dal file sorgente.
     */
    private Asset originalAsset(SourceFile source, String sha256, boolean isVideo, JsonNode exif, Asset preview) throws IOException {
        String ext = Pipeline.extension(source.fileName());
        Dimensions dims = isVideo ? tools.videoDimensions(source.absolutePath()) : originalImageDimensions(exif, preview);
        return new Asset(AssetSpec.ORIGINAL.name(), isVideo ? "VIDEO" : "IMAGE", //
                dims == null ? null : dims.width(), dims == null ? null : dims.height(), //
                Files.size(source.absolutePath()), //
                Pipeline.CONTENT_TYPE_BY_EXT.getOrDefault(ext, "application/octet-stream"), //
                "v" + Pipeline.VERSION + "/" + AssetSpec.ORIGINAL.subdir + "/" + sha256 + ext);
    }

    /**
     * Dimensioni dell'originale come le vede l'utente. Il valore di ImageSize di exiftool può essere
     * pre-rotazione (HEIC, JPEG con Orientation): il verso si prende dalla preview generata, che ha già
     * i pixel orientati; senza preview si usa l'EXIF Orientation.
     */
    static Dimensions originalImageDimensions(JsonNode exif, Asset preview) {
        Dimensions raw = parseImageSize(exif.path("ImageSize").asText(null));
        if (raw == null) {
            return null;
        }
        if (preview != null && preview.width() != null && preview.height() != null) {
            return raw.orientedLike(new Dimensions(preview.width(), preview.height()));
        }
        int orientation = exif.path("Orientation").asInt(1);
        return orientation >= 5 && orientation <= 8 ? raw.swapped() : raw;
    }

    /** "6000x4000" oppure "6000 4000" (formato di exiftool con -n). */
    static Dimensions parseImageSize(String value) {
        if (value == null) {
            return null;
        }
        var m = IMAGE_SIZE.matcher(value.strip());
        return m.matches() ? new Dimensions(Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2))) : null;
    }

    private static void checkDimensions(Asset asset, AssetSpec spec, List<Failure> failures) {
        if (asset.width() == null || asset.height() == null) {
            failures.add(new Failure("dimensions:" + spec.name(), "asset generato correttamente ma non è stato possibile determinarne width/height"));
        }
    }

    private static Double number(JsonNode exif, String field) {
        JsonNode v = exif.get(field);
        if (v == null || v.isNull()) {
            return null;
        }
        if (v.isNumber()) {
            return v.asDouble();
        }
        try {
            return Double.parseDouble(v.asText());
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
