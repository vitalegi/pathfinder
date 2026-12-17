package it.vitalegi.pathfinder.ingestion.log;

import com.fasterxml.jackson.annotation.JsonInclude;
import it.vitalegi.pathfinder.ingestion.state.JsonlJournal;

import java.io.Closeable;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Path;
import java.time.Clock;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Log degli eventi: riga leggibile in console, con data e ora di Roma all'inizio per leggere le durate, e riga JSON
 * nel file di log (timestamp UTC).
 */
public final class EventLog implements Closeable {

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Event(String timestamp, String stage, String file, String hash, String reason) {
    }

    private static final ZoneId ROME = ZoneId.of("Europe/Rome");
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final JsonlJournal<Event> journal;
    private final PrintStream console;
    private final Clock clock;

    public EventLog(Path file, PrintStream console, Clock clock) {
        this.journal = new JsonlJournal<>(file, Event.class);
        this.console = console;
        this.clock = clock;
    }

    public synchronized void info(String message) {
        if (message.isEmpty()) {
            console.println();
            return;
        }
        int start = 0;
        while (start < message.length() && message.charAt(start) == '\n') {
            start++;
        }
        console.println(message.substring(0, start) + now() + " " + message.substring(start));
    }

    /** Più righe con un solo timestamp sulla prima, ad esempio il riepilogo finale. */
    public synchronized void block(List<String> lines) {
        for (int i = 0; i < lines.size(); i++) {
            console.println(i == 0 ? now() + " " + lines.get(i) : lines.get(i));
        }
    }

    private String now() {
        return TIME.format(clock.instant().atZone(ROME));
    }

    public synchronized void event(String stage, String file, String hash, String reason) {
        console.println(now() + "   [" + stage + "] " + (reason == null ? "" : reason));
        try {
            journal.append(new Event(clock.instant().toString(), stage, file, hash, reason));
        } catch (IOException e) {
            console.println("  [log] impossibile scrivere il log: " + e.getMessage());
        }
    }

    @Override
    public void close() throws IOException {
        journal.close();
    }
}
