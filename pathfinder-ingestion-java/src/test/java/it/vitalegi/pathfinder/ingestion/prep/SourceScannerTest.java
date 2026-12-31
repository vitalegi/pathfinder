package it.vitalegi.pathfinder.ingestion.prep;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SourceScannerTest {

    @TempDir
    Path source;

    @Test
    void scan_filesInSeveralFolders_fromTheLastPathToTheFirst() throws Exception {
        write("2024/01/a.jpg");
        write("2025/12/b.jpg");
        write("2025/12/a.jpg");
        write("2024/06/c.mp4");
        write("2025/12/note.txt");

        var paths = SourceScanner.scan(source).stream().map(SourceFile::relativePath).toList();

        assertEquals(List.of("2025/12/b.jpg", "2025/12/a.jpg", "2024/06/c.mp4", "2024/01/a.jpg"), paths);
    }

    private void write(String relativePath) throws Exception {
        Path file = source.resolve(relativePath);
        Files.createDirectories(file.getParent());
        Files.writeString(file, relativePath);
    }
}
