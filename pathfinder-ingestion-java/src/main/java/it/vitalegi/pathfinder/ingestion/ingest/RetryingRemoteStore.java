package it.vitalegi.pathfinder.ingestion.ingest;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.function.Consumer;

/**
 * Ritenta upload ed eliminazioni falliti con una connessione nuova. Dopo ogni errore chiude lo store sottostante,
 * che si riconnette alla chiamata successiva: una connessione caduta (rete del PC, Docker Desktop) costa al massimo
 * qualche secondo invece di far fallire tutti i file seguenti.
 */
public class RetryingRemoteStore implements RemoteStore {

    /** Attese prima di ogni nuovo tentativo: 3 tentativi in tutto. */
    public static final List<Duration> DEFAULT_DELAYS = List.of(Duration.ofSeconds(5), Duration.ofSeconds(30));

    @FunctionalInterface
    public interface Sleeper {
        void sleep(Duration duration) throws InterruptedException;
    }

    @FunctionalInterface
    private interface Call<T> {
        T run() throws IOException;
    }

    private final RemoteStore delegate;
    private final List<Duration> delays;
    private final Sleeper sleeper;
    private final Consumer<String> log;

    public RetryingRemoteStore(RemoteStore delegate, List<Duration> delays, Sleeper sleeper, Consumer<String> log) {
        this.delegate = delegate;
        this.delays = List.copyOf(delays);
        this.sleeper = sleeper;
        this.log = log;
    }

    public static RetryingRemoteStore withDefaults(RemoteStore delegate, Consumer<String> log) {
        return new RetryingRemoteStore(delegate, DEFAULT_DELAYS, d -> Thread.sleep(d.toMillis()), log);
    }

    @Override
    public void upload(Path local, String remotePath) throws IOException {
        call(() -> {
            delegate.upload(local, remotePath);
            return null;
        });
    }

    @Override
    public boolean delete(String remotePath) throws IOException {
        return call(() -> delegate.delete(remotePath));
    }

    private <T> T call(Call<T> call) throws IOException {
        for (int attempt = 0; ; attempt++) {
            try {
                return call.run();
            } catch (IOException e) {
                // connessione probabilmente rotta: il prossimo utilizzo ne apre una nuova
                closeDelegate(e);
                if (attempt >= delays.size()) {
                    throw e;
                }
                Duration delay = delays.get(attempt);
                log.accept(String.format("errore SFTP (%s): nuovo tentativo %d/%d tra %d s con una connessione nuova", //
                        e.getMessage(), attempt + 2, delays.size() + 1, delay.toSeconds()));
                try {
                    sleeper.sleep(delay);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    e.addSuppressed(ie);
                    throw e;
                }
            }
        }
    }

    private void closeDelegate(IOException cause) {
        try {
            delegate.close();
        } catch (IOException | RuntimeException closeError) {
            cause.addSuppressed(closeError);
        }
    }

    @Override
    public void close() throws IOException {
        delegate.close();
    }
}
