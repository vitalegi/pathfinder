package it.vitalegi.pathfinder.ingestion.state;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StateStoreTest {

    private static StateRecord rec(String path, String sha, Status status) {
        return new StateRecord(path, 10, 20, sha, 4, status, false, "2026-11-27T10:00:00Z", null);
    }

    @Test
    void put_lastRecordWins_andSurvivesReopen(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("state.jsonl");
        try (var store = StateStore.open(file)) {
            store.put(rec("a/IMG,1 \"x\".jpg", "s1", Status.PREPARED));
            store.put(rec("b/IMG_2.jpg", "s2", Status.PREPARED));
            store.put(rec("a/IMG,1 \"x\".jpg", "s1", Status.UPLOADED));
        }
        assertEquals(3, Files.readAllLines(file).size(), "registro in sola aggiunta");
        try (var store = StateStore.open(file)) {
            assertEquals(Status.UPLOADED, store.get("a/IMG,1 \"x\".jpg").orElseThrow().status());
            assertEquals(2, store.all().size());
        }
        assertEquals(2, Files.readAllLines(file).size(), "compattato all'apertura");
    }

    @Test
    void open_discardsTruncatedLastLine_andKeepsAppending(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("state.jsonl");
        try (var store = StateStore.open(file)) {
            store.put(rec("a.jpg", "s1", Status.UPLOADED));
        }
        Files.writeString(file, "{\"path\":\"b.jpg\",\"size\":1", StandardCharsets.UTF_8, StandardOpenOption.APPEND);
        try (var store = StateStore.open(file)) {
            assertEquals(1, store.invalidLines());
            assertEquals(List.of("a.jpg"), store.all().stream().map(StateRecord::path).toList());
            store.put(rec("c.jpg", "s3", Status.PREPARED));
        }
        try (var store = StateStore.open(file)) {
            assertEquals(0, store.invalidLines());
            assertEquals(2, store.all().size());
        }
    }

    @Test
    void appendAfterLineWithoutNewline_startsOnNewLine(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("state.jsonl");
        try (var store = StateStore.open(file)) {
            store.put(rec("a.jpg", "s1", Status.UPLOADED));
        }
        String content = Files.readString(file);
        Files.writeString(file, content.substring(0, content.length() - 1));
        var journal = new JsonlJournal<>(file, StateRecord.class);
        journal.append(rec("b.jpg", "s2", Status.UPLOADED));
        journal.close();
        assertEquals(2, journal.load().records().size());
    }

    @Test
    void bySha_followsPathChanges(@TempDir Path dir) throws Exception {
        try (var store = StateStore.open(dir.resolve("state.jsonl"))) {
            store.put(rec("a.jpg", "s1", Status.UPLOADED));
            store.put(rec("copy/a.jpg", "s1", Status.UPLOADED));
            assertEquals(2, store.bySha("s1").size());
            store.put(rec("a.jpg", "s2", Status.PREPARED));
            assertEquals(List.of("copy/a.jpg"), store.bySha("s1").stream().map(StateRecord::path).toList());
            assertEquals(List.of("a.jpg"), store.bySha("s2").stream().map(StateRecord::path).toList());
        }
    }

    @Test
    void cleanupStore_deduplicatesAndRemoves(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("asset-cleanup.jsonl");
        try (var store = CleanupStore.open(file)) {
            store.addAll(List.of(new CleanupEntry("s1", "v3/preview/s1.jpg", 3, "t"), new CleanupEntry("s1", "v3/original/s1.heic", 3, "t")));
            store.addAll(List.of(new CleanupEntry("s1", "v3/preview/s1.jpg", 3, "t")));
            assertEquals(2, store.entries().size());
            store.removeAll(java.util.Set.of("v3/preview/s1.jpg"));
        }
        try (var store = CleanupStore.open(file)) {
            assertEquals(List.of("v3/original/s1.heic"), store.entries().stream().map(CleanupEntry::storagePath).toList());
        }
    }

    @Test
    void directoryLock_preventsSecondRun(@TempDir Path dir) throws Exception {
        try (var lock = DirectoryLock.acquire(dir.resolve(".pathfinder.lock"))) {
            var e = assertThrows(IllegalStateException.class, () -> DirectoryLock.acquire(dir.resolve(".pathfinder.lock")));
            assertTrue(e.getMessage().contains("Un'altra esecuzione"));
        }
        DirectoryLock.acquire(dir.resolve(".pathfinder.lock")).close();
    }
}
