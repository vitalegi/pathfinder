package it.vitalegi.pathfinder.ingestion;

import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/** Costanti della pipeline, condivise da preparation e ingestion. */
public final class Pipeline {

    /**
     * Unica e condivisa tra i due main: va incrementata ogni volta che cambia qualcosa che invalida
     * un file già processato (dimensione di una miniatura, struttura del manifest, estrazione dei tag...).
     * Incrementarla fa rigenerare e ricaricare tutti i file elaborati con una versione precedente.
     * <p>
     * ⚠️ Prima di incrementarla: sul server gli asset finiscono in una cartella nuova {@code v<N>/}, creata
     * dall'upload senza permesso di scrittura per il gruppo, e il backend non riuscirebbe a cancellarne i file
     * (eliminazione definitiva dal Cestino). Dopo il primo upload va ridata la scrittura al gruppo sulle cartelle
     * nuove (procedura nella documentazione degli stack dell'host).
     */
    public static final int VERSION = 4;

    public static final Set<String> PHOTO_EXT = Set.of(".heic", ".jpg", ".jpeg", ".png", ".webp", ".tiff", ".dng", ".arw", ".cr2");
    public static final Set<String> VIDEO_EXT = Set.of(".mov", ".mp4", ".avi", ".mkv", ".m4v");

    /** Content-Type dell'asset ORIGINAL, che è una copia 1:1 del sorgente. */
    public static final Map<String, String> CONTENT_TYPE_BY_EXT = Map.ofEntries( //
            Map.entry(".heic", "image/heic"), //
            Map.entry(".jpg", "image/jpeg"), //
            Map.entry(".jpeg", "image/jpeg"), //
            Map.entry(".png", "image/png"), //
            Map.entry(".webp", "image/webp"), //
            Map.entry(".tiff", "image/tiff"), //
            Map.entry(".dng", "image/x-adobe-dng"), //
            Map.entry(".arw", "image/x-sony-arw"), //
            Map.entry(".cr2", "image/x-canon-cr2"), //
            Map.entry(".mov", "video/quicktime"), //
            Map.entry(".mp4", "video/mp4"), //
            Map.entry(".avi", "video/x-msvideo"), //
            Map.entry(".mkv", "video/x-matroska"), //
            Map.entry(".m4v", "video/x-m4v"));

    /**
     * Asset generati per ogni media. ORIGINAL non ha una dimensione: è il file sorgente, caricato così
     * com'è. keepAsVideo: per un video sorgente, se l'asset resta un video (PREVIEW) o diventa un
     * fotogramma JPEG (le due miniature).
     */
    public enum AssetSpec {
        THUMB_SMALL(300, "thumb_small", false), //
        THUMB_LARGE(600, "thumb_large", false), //
        PREVIEW(1200, "preview", true), //
        ORIGINAL(null, "original", true);

        public final Integer size;
        public final String subdir;
        public final boolean keepAsVideo;

        AssetSpec(Integer size, String subdir, boolean keepAsVideo) {
            this.size = size;
            this.subdir = subdir;
            this.keepAsVideo = keepAsVideo;
        }
    }

    /**
     * Cartelle che NON diventano album (organizzazione per anno/mese dei tool di export). Il singolo nome
     * di cartella deve corrispondere per intero a uno dei pattern.
     */
    public static final List<Pattern> EXCLUDED_ALBUM_FOLDER_PATTERNS = List.of( //
            Pattern.compile("\\d{4}"), // 2020
            Pattern.compile("\\d{4}-\\d{2}"), // 2021-01
            Pattern.compile("\\d{4}0000")); // 20210000

    public static final String ALBUM_NAMESPACE = "Etichetta";
    public static final String ALBUM_NAME = "Album";
    public static final String EXIF_NAMESPACE = "EXIF";
    public static final String SOURCE_FOLDER_PATH = "FOLDER_PATH";
    public static final String SOURCE_FILE_METADATA = "FILE_METADATA";

    /** Campi chiesti a exiftool. */
    public static final List<String> EXIFTOOL_TAGS = List.of( //
            "CreateDate", "OffsetTime", "DateTimeOriginal", "OffsetTimeOriginal", //
            "GPSLatitude", "GPSLongitude", "GPSAltitude", "ImageSize", //
            "Orientation", "Rotation", "MIMEType", "HDR", "GainMapVersion", "HdrHeadroom", //
            "Make", "Model", "LensModel", "FocalLength", "FNumber", "ISO");

    /**
     * Campi EXIF già usati per le colonne di Media, o da non trasformare in tag. SourceFile non è EXIF:
     * exiftool lo include sempre nel JSON (path con cui è stato invocato).
     */
    public static final Set<String> EXIF_FIELDS_MAPPED_TO_MEDIA = Set.of( //
            "DateTimeOriginal", "OffsetTimeOriginal", "CreateDate", "OffsetTime", //
            "GPSLatitude", "GPSLongitude", "GPSAltitude", "SourceFile");

    public static final String METADATA_DIR = "metadata";
    public static final String STATE_FILE = "state.jsonl";
    public static final String CLEANUP_FILE = "asset-cleanup.jsonl";
    public static final String PREPARATION_LOG = "preparation.log.jsonl";
    public static final String INGESTION_LOG = "ingestion.log.jsonl";
    public static final String LOCK_FILE = ".pathfinder.lock";

    private Pipeline() {
    }

    /** Estensione in minuscolo, punto incluso (".heic"); stringa vuota se assente. */
    public static String extension(String fileName) {
        int dot = fileName.lastIndexOf('.');
        return dot < 0 ? "" : fileName.substring(dot).toLowerCase(Locale.ROOT);
    }

    public static String extension(Path path) {
        return extension(path.getFileName().toString());
    }

    public static boolean isPhoto(String fileName) {
        return PHOTO_EXT.contains(extension(fileName));
    }

    public static boolean isVideo(String fileName) {
        return VIDEO_EXT.contains(extension(fileName));
    }

    public static boolean isSupported(String fileName) {
        return isPhoto(fileName) || isVideo(fileName);
    }

    /** Prefisso degli storagePath della versione corrente, es. "v4/". */
    public static String versionPrefix() {
        return "v" + VERSION + "/";
    }
}
