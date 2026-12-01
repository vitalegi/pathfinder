package it.vitalegi.pathfinder.ingestion.state;

import it.vitalegi.pathfinder.ingestion.Json;

import java.io.ByteArrayOutputStream;
import java.io.Closeable;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * File JSON Lines in sola aggiunta: una riga per record, scritta e sincronizzata su disco subito.
 * In lettura le righe non valide (es. l'ultima, troncata da un crash) vengono scartate e contate.
 */
public final class JsonlJournal<T> implements Closeable {

    public record Loaded<T>(List<T> records, int invalidLines) {
    }

    private final Path file;
    private final Class<T> type;
    private FileChannel appender;

    public JsonlJournal(Path file, Class<T> type) {
        this.file = file;
        this.type = type;
    }

    public Path file() {
        return file;
    }

    public Loaded<T> load() throws IOException {
        if (!Files.exists(file)) {
            return new Loaded<>(List.of(), 0);
        }
        List<T> records = new ArrayList<>();
        int invalid = 0;
        for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
            if (line.isBlank()) {
                continue;
            }
            try {
                T value = Json.MAPPER.readValue(line, type);
                if (value == null) {
                    invalid++;
                } else {
                    records.add(value);
                }
            } catch (IOException e) {
                invalid++;
            }
        }
        return new Loaded<>(records, invalid);
    }

    /** Riscrive il file con i soli record indicati (compattazione), in modo atomico. */
    public void rewrite(Collection<T> records) throws IOException {
        closeAppender();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        for (T record : records) {
            out.write(Json.MAPPER.writeValueAsBytes(record));
            out.write('\n');
        }
        AtomicFiles.write(file, out.toByteArray());
    }

    public void append(T record) throws IOException {
        appendAll(List.of(record));
    }

    public void appendAll(Collection<T> records) throws IOException {
        if (records.isEmpty()) {
            return;
        }
        if (appender == null) {
            Files.createDirectories(file.toAbsolutePath().getParent());
            appender = FileChannel.open(file, StandardOpenOption.CREATE, StandardOpenOption.WRITE, StandardOpenOption.APPEND);
            ensureEndsWithNewline();
        }
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        for (T record : records) {
            out.write(Json.MAPPER.writeValueAsBytes(record));
            out.write('\n');
        }
        ByteBuffer buffer = ByteBuffer.wrap(out.toByteArray());
        while (buffer.hasRemaining()) {
            appender.write(buffer);
        }
        appender.force(false);
    }

    /** Se un crash ha lasciato l'ultima riga senza "\n", la nuova riga non deve attaccarsi a quella. */
    private void ensureEndsWithNewline() throws IOException {
        long size = appender.size();
        if (size == 0) {
            return;
        }
        try (FileChannel reader = FileChannel.open(file, StandardOpenOption.READ)) {
            ByteBuffer last = ByteBuffer.allocate(1);
            reader.read(last, size - 1);
            if (last.get(0) != '\n') {
                appender.write(ByteBuffer.wrap(new byte[]{'\n'}));
            }
        }
    }

    private void closeAppender() throws IOException {
        if (appender != null) {
            appender.close();
            appender = null;
        }
    }

    @Override
    public void close() throws IOException {
        closeAppender();
    }
}
