package it.vitalegi.pathfinder.ingestion.cli;

import java.nio.file.Path;

/**
 * Argomenti dei due main.
 *
 * @param sourceDir   cartella sorgente (OneDrive)
 * @param outputDir   cartella d'appoggio con asset, manifest e stato
 * @param file        elabora solo questo file sorgente (opzionale)
 * @param limit       massimo numero di file da elaborare in questa esecuzione (opzionale)
 * @param retryFailed ritenta anche i file la cui preparation è fallita (solo preparation)
 * @param noUpload    prepara senza caricare (solo preparation)
 * @param envFile     file .env da leggere (opzionale)
 * @param pruneUploadedAssets elimina gli asset locali dei media già caricati (solo ingestion)
 * @param help        stampa l'uso ed esce
 */
public record Args(Path sourceDir, Path outputDir, Path file, Integer limit, boolean retryFailed, boolean noUpload,
                   Path envFile, boolean pruneUploadedAssets, boolean help) {
}
