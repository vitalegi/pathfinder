package it.vitalegi.pathfinder.ingestion.log;

import com.fasterxml.jackson.annotation.JsonInclude;
import it.vitalegi.pathfinder.ingestion.state.JsonlJournal;

import java.io.Closeable;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Path;
import java.time.Clock;

/** Log degli eventi: riga leggibile in console e riga JSON nel file di log. */
public final class EventLog implements Closeable {

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Event(String timestamp, String stage, String file, String hash, String reason) {
    }

    private final JsonlJournal<Event> journal;
    private final PrintStream console;
    private final Clock clock;

    public EventLog(Path file, PrintStream console, Clock clock) {
        this.journal = new JsonlJournal<>(file, Event.class);
        this.console = console;
        this.clock = clock;
    }

    public void info(String message) {
        console.println(message);
    }

    public void event(String stage, String file, String hash, String reason) {
        console.println("  [" + stage + "] " + (reason == null ? "" : reason));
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
