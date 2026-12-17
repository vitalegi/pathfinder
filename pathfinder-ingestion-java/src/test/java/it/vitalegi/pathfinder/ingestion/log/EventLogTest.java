package it.vitalegi.pathfinder.ingestion.log;

import it.vitalegi.pathfinder.ingestion.testutil.TestClock;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;

class EventLogTest {

    @TempDir
    Path dir;

    private String print(java.util.function.Consumer<EventLog> action) throws Exception {
        var out = new ByteArrayOutputStream();
        // TestClock.FIXED = 2026-11-27T10:00:00Z, cioè le 11:00 a Roma (CET)
        try (var log = new EventLog(dir.resolve("log.jsonl"), new PrintStream(out, true, StandardCharsets.UTF_8), TestClock.FIXED)) {
            action.accept(log);
        }
        return out.toString(StandardCharsets.UTF_8).replace("\r\n", "\n");
    }

    @Test
    void info_prefixesTheLocalTimeOfRome() throws Exception {
        assertEquals("2026-11-27 11:00:00 [1/3] IMG_1.jpg\n", print(log -> log.info("[1/3] IMG_1.jpg")));
    }

    @Test
    void info_keepsLeadingBlankLinesBeforeTheTimestamp() throws Exception {
        assertEquals("\n2026-11-27 11:00:00 Limite raggiunto\n", print(log -> log.info("\nLimite raggiunto")));
    }

    @Test
    void event_isTimestampedToo() throws Exception {
        assertEquals("2026-11-27 11:00:00   [upload] connection reset\n", print(log -> log.event("upload", "a.jpg", "abc", "connection reset")));
    }

    @Test
    void lines_printsAMultiLineBlockWithOneTimestamp() throws Exception {
        assertEquals("2026-11-27 11:00:00 Riepilogo\n  riga 1\n  riga 2\n", print(log -> log.block(java.util.List.of("Riepilogo", "  riga 1", "  riga 2"))));
    }
}
