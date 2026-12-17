package it.vitalegi.pathfinder.ingestion.ingest;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RetryingRemoteStoreTest {

    private static final List<Duration> DELAYS = List.of(Duration.ofSeconds(2), Duration.ofSeconds(10));

    /** Store finto: fallisce le prime {@code failures} chiamate e registra chiamate e chiusure. */
    private static final class FlakyStore implements RemoteStore {
        int failures;
        final List<String> calls = new ArrayList<>();
        int closes;

        FlakyStore(int failures) {
            this.failures = failures;
        }

        private void maybeFail(String call) throws IOException {
            calls.add(call);
            if (failures > 0) {
                failures--;
                throw new IOException("inputstream is closed");
            }
        }

        @Override
        public void upload(Path local, String remotePath) throws IOException {
            maybeFail("upload " + remotePath);
        }

        @Override
        public boolean delete(String remotePath) throws IOException {
            maybeFail("delete " + remotePath);
            return true;
        }

        @Override
        public void close() {
            closes++;
        }
    }

    private final List<Duration> slept = new ArrayList<>();
    private final List<String> logged = new ArrayList<>();

    private RetryingRemoteStore retrying(RemoteStore delegate) {
        return new RetryingRemoteStore(delegate, DELAYS, slept::add, logged::add);
    }

    @Test
    void upload_afterTransientFailure_reconnectsAndSucceeds() throws IOException {
        var delegate = new FlakyStore(1);

        retrying(delegate).upload(Path.of("a.jpg"), "/media/v4/preview/a.jpg");

        assertEquals(List.of("upload /media/v4/preview/a.jpg", "upload /media/v4/preview/a.jpg"), delegate.calls);
        assertEquals(1, delegate.closes, "la connessione rotta va chiusa prima di riprovare");
        assertEquals(List.of(Duration.ofSeconds(2)), slept);
        assertEquals(1, logged.size());
        assertTrue(logged.getFirst().contains("inputstream is closed"), logged.getFirst());
    }

    @Test
    void upload_failingEveryAttempt_throwsLastErrorAndLeavesTheConnectionClosed() {
        var delegate = new FlakyStore(10);

        var error = assertThrows(IOException.class, () -> retrying(delegate).upload(Path.of("a.jpg"), "/a.jpg"));

        assertEquals("inputstream is closed", error.getMessage());
        assertEquals(3, delegate.calls.size(), "un tentativo più uno per ogni attesa");
        assertEquals(DELAYS, slept);
        assertEquals(3, delegate.closes, "anche dopo l'ultimo errore: il file successivo parte da una connessione nuova");
    }

    @Test
    void delete_afterTransientFailure_retriesAndReturnsTheResult() throws IOException {
        var delegate = new FlakyStore(2);

        assertTrue(retrying(delegate).delete("/a.jpg"));

        assertEquals(3, delegate.calls.size());
        assertEquals(DELAYS, slept);
    }

    @Test
    void upload_withoutFailures_doesNotWaitOrReconnect() throws IOException {
        var delegate = new FlakyStore(0);

        retrying(delegate).upload(Path.of("a.jpg"), "/a.jpg");

        assertEquals(1, delegate.calls.size());
        assertEquals(0, delegate.closes);
        assertTrue(slept.isEmpty());
        assertTrue(logged.isEmpty());
    }

    @Test
    void upload_interruptedWhileWaiting_stopsRetryingAndKeepsTheInterruptFlag() {
        var delegate = new FlakyStore(10);
        var store = new RetryingRemoteStore(delegate, DELAYS, d -> {
            throw new InterruptedException();
        }, logged::add);

        var error = assertThrows(IOException.class, () -> store.upload(Path.of("a.jpg"), "/a.jpg"));

        assertEquals(1, delegate.calls.size());
        assertSame(InterruptedException.class, error.getSuppressed()[0].getClass());
        assertTrue(Thread.interrupted(), "il flag di interruzione va ripristinato");
        assertFalse(Thread.currentThread().isInterrupted());
    }

    @Test
    void close_closesTheDelegate() throws IOException {
        var delegate = new FlakyStore(0);

        retrying(delegate).close();

        assertEquals(1, delegate.closes);
    }
}
