package it.vitalegi.pathfinder.ingestion.prep;

import java.nio.file.Path;

/**
 * File sorgente con le informazioni lette dal filesystem senza aprirlo.
 *
 * @param absolutePath path assoluto
 * @param relativePath path relativo alla cartella sorgente, con "/" come separatore
 * @param size         dimensione in byte
 * @param lastModified data di ultima modifica (epoch millis)
 */
public record SourceFile(Path absolutePath, String relativePath, long size, long lastModified) {

    public String fileName() {
        return absolutePath.getFileName().toString();
    }
}
