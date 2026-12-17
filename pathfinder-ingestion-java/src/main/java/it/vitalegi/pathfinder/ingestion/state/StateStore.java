package it.vitalegi.pathfinder.ingestion.state;

import java.io.Closeable;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Stato della pipeline in state.jsonl: registro in sola aggiunta, in cui per ogni path vale l'ultima riga.
 * All'apertura il registro viene compattato (una riga per path), così non cresce all'infinito.
 */
public final class StateStore implements Closeable {

    private final JsonlJournal<StateRecord> journal;
    private final Map<String, StateRecord> byPath = new LinkedHashMap<>();
    private final Map<String, List<String>> pathsBySha = new LinkedHashMap<>();
    private final int invalidLines;

    private StateStore(JsonlJournal<StateRecord> journal, List<StateRecord> records, int invalidLines) {
        this.journal = journal;
        this.invalidLines = invalidLines;
        records.forEach(this::index);
    }

    public static StateStore open(Path file) throws IOException {
        var journal = new JsonlJournal<>(file, StateRecord.class);
        var loaded = journal.load();
        var store = new StateStore(journal, loaded.records(), loaded.invalidLines());
        if (loaded.invalidLines() > 0 || loaded.records().size() != store.byPath.size()) {
            journal.rewrite(store.byPath.values());
        }
        return store;
    }

    /** Righe scartate in apertura perché non valide (es. troncate da un crash). */
    public int invalidLines() {
        return invalidLines;
    }

    public synchronized Optional<StateRecord> get(String path) {
        return Optional.ofNullable(byPath.get(path));
    }

    public synchronized List<StateRecord> bySha(String sha256) {
        List<StateRecord> result = new ArrayList<>();
        for (String path : pathsBySha.getOrDefault(sha256, List.of())) {
            StateRecord r = byPath.get(path);
            if (r != null && r.sha256().equals(sha256)) {
                result.add(r);
            }
        }
        return result;
    }

    public synchronized Collection<StateRecord> all() {
        return List.copyOf(byPath.values());
    }

    public synchronized void put(StateRecord record) throws IOException {
        putAll(List.of(record));
    }

    public synchronized void putAll(List<StateRecord> records) throws IOException {
        journal.appendAll(records);
        records.forEach(this::index);
    }

    private void index(StateRecord record) {
        byPath.remove(record.path());
        byPath.put(record.path(), record);
        List<String> paths = pathsBySha.computeIfAbsent(record.sha256(), k -> new ArrayList<>());
        if (!paths.contains(record.path())) {
            paths.add(record.path());
        }
    }

    @Override
    public synchronized void close() throws IOException {
        journal.close();
    }
}
