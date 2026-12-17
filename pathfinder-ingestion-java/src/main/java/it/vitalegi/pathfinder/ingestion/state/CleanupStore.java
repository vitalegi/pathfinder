package it.vitalegi.pathfinder.ingestion.state;

import java.io.Closeable;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Asset orfani da eliminare dal server: con un bump di versione lo storagePath cambia, quindi i path
 * vecchi non sono più referenziati e vanno rimossi esplicitamente.
 */
public final class CleanupStore implements Closeable {

    private final JsonlJournal<CleanupEntry> journal;
    private final Map<String, CleanupEntry> byStoragePath = new LinkedHashMap<>();

    private CleanupStore(JsonlJournal<CleanupEntry> journal, List<CleanupEntry> entries) {
        this.journal = journal;
        entries.forEach(e -> byStoragePath.put(e.storagePath(), e));
    }

    public static CleanupStore open(Path file) throws IOException {
        var journal = new JsonlJournal<>(file, CleanupEntry.class);
        var loaded = journal.load();
        var store = new CleanupStore(journal, loaded.records());
        if (loaded.invalidLines() > 0 || loaded.records().size() != store.byStoragePath.size()) {
            journal.rewrite(store.byStoragePath.values());
        }
        return store;
    }

    public synchronized List<CleanupEntry> entries() {
        return new ArrayList<>(byStoragePath.values());
    }

    public synchronized void addAll(List<CleanupEntry> entries) throws IOException {
        List<CleanupEntry> fresh = entries.stream().filter(e -> !byStoragePath.containsKey(e.storagePath())).toList();
        journal.appendAll(fresh);
        fresh.forEach(e -> byStoragePath.put(e.storagePath(), e));
    }

    public synchronized void removeAll(Set<String> storagePaths) throws IOException {
        if (storagePaths.isEmpty()) {
            return;
        }
        storagePaths.forEach(byStoragePath::remove);
        journal.rewrite(byStoragePath.values());
    }

    @Override
    public synchronized void close() throws IOException {
        journal.close();
    }
}
