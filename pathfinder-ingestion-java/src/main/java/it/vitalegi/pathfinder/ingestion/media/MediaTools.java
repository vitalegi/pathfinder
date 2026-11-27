package it.vitalegi.pathfinder.ingestion.media;

import com.fasterxml.jackson.databind.node.ObjectNode;

import java.nio.file.Path;

/** Operazioni sui file multimediali; l'implementazione reale invoca exiftool, ffprobe, ffmpeg e ImageMagick. */
public interface MediaTools {

    /** Metadati exiftool (-n: valori numerici); oggetto vuoto se exiftool non restituisce nulla. */
    ObjectNode exif(Path source);

    /** Durata di un video in secondi, null se non determinabile. */
    Double durationSeconds(Path video);

    /** Dimensioni di un video con la rotazione applicata, null se non determinabili. */
    Dimensions videoDimensions(Path video);

    /** Dimensioni di un'immagine generata (JPEG senza EXIF), null se non determinabili. */
    Dimensions imageDimensions(Path image);

    /** JPEG ridotto entro size×size, con i pixel già orientati. */
    ToolOutcome makeImageAsset(Path source, Path out, int size, Integer orientation);

    /** Fotogramma JPEG di un video, entro size×size. */
    ToolOutcome makeVideoFrame(Path source, Path out, Double durationSeconds, int size);

    /** Video MP4 ridotto entro size×size. */
    ToolOutcome makeVideoScaled(Path source, Path out, int size);
}
