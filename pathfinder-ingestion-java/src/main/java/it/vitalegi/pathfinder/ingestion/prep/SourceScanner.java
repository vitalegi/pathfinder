package it.vitalegi.pathfinder.ingestion.prep;

import it.vitalegi.pathfinder.ingestion.Pipeline;

import java.io.IOException;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Elenco dei file sorgente, in ordine inverso di path (dall'ultimo al primo). Legge solo gli attributi (dimensione,
 * data di modifica): con OneDrive Files On-Demand questo non scarica i file.
 */
public final class SourceScanner {

    private SourceScanner() {
    }

    public static List<SourceFile> scan(Path sourceDir) throws IOException {
        Path root = sourceDir.toAbsolutePath().normalize();
        List<SourceFile> files = new ArrayList<>();
        Files.walkFileTree(root, new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) {
                if (isCandidate(file, attrs)) {
                    files.add(toSourceFile(root, file, attrs));
                }
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult visitFileFailed(Path file, IOException exc) {
                // file illeggibile: lo si ignora qui, senza bloccare la scansione
                return FileVisitResult.CONTINUE;
            }
        });
        // dall'ultimo path al primo: con le cartelle anno/mese si elaborano prima i file più recenti
        files.sort(Comparator.comparing(SourceFile::relativePath).reversed());
        return files;
    }

    /** Il singolo file passato con --file, che deve stare dentro la cartella sorgente. */
    public static SourceFile single(Path sourceDir, Path file) throws IOException {
        Path root = sourceDir.toAbsolutePath().normalize();
        Path abs = (file.isAbsolute() ? file : root.resolve(file)).normalize();
        if (!Files.exists(abs)) {
            abs = file.toAbsolutePath().normalize();
        }
        if (!abs.startsWith(root)) {
            throw new IllegalArgumentException("--file " + file + " non è dentro la cartella sorgente " + root);
        }
        BasicFileAttributes attrs = Files.readAttributes(abs, BasicFileAttributes.class);
        if (!isCandidate(abs, attrs)) {
            throw new IllegalArgumentException("--file " + file + " non è un file foto/video supportato");
        }
        return toSourceFile(root, abs, attrs);
    }

    /** Path relativo alla cartella sorgente, con "/" anche su Windows. */
    public static String relativePath(Path root, Path file) {
        Path rel = root.relativize(file);
        List<String> parts = new ArrayList<>();
        rel.forEach(p -> parts.add(p.toString()));
        return String.join("/", parts);
    }

    private static boolean isCandidate(Path file, BasicFileAttributes attrs) {
        // Su Windows i file di OneDrive non ancora scaricati sono reparse point, che Java
        // classifica come "other" e non come regular file: vanno accettati entrambi.
        return !attrs.isDirectory() && (attrs.isRegularFile() || attrs.isOther()) && Pipeline.isSupported(file.getFileName().toString());
    }

    private static SourceFile toSourceFile(Path root, Path file, BasicFileAttributes attrs) {
        return new SourceFile(file, relativePath(root, file), attrs.size(), attrs.lastModifiedTime().toMillis());
    }
}
