package it.vitalegi.pathfinder.ingestion.ingest;

import it.vitalegi.pathfinder.ingestion.log.EventLog;
import it.vitalegi.pathfinder.ingestion.log.Ticker;

import java.util.List;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.TimeUnit;

/**
 * Invia in un thread separato, mentre la preparazione passa al file successivo. La coda è limitata: se gli invii
 * sono più lenti, la preparazione aspetta invece di riempire il disco di asset in attesa. Appena parte, il thread
 * invia l'arretrato (media già pronti da esecuzioni precedenti), poi i media della coda. A fine preparazione
 * {@link #finish()} mette in coda un marcatore di fine e aspetta che il thread svuoti la coda.
 */
public final class BackgroundUploads implements Uploads {

    /** Media pronti in attesa di invio, oltre a quello in corso. */
    public static final int DEFAULT_CAPACITY = 20;

    private static final String END = "<fine>";

    private final Uploader uploader;
    private final Ticker ticker;
    private final EventLog log;
    private final BlockingQueue<String> queue;
    private final Thread worker;
    private volatile Throwable fatal;
    // scritti solo dal thread di invio, letti dopo join()
    private int uploaded;
    private int failed;
    private long nanos;

    private final List<String> backlog;

    public BackgroundUploads(Uploader uploader, int capacity, Ticker ticker, EventLog log) {
        this(uploader, List.of(), capacity, ticker, log);
    }

    /** @param backlog media già pronti all'avvio, inviati per primi senza occupare la coda */
    public BackgroundUploads(Uploader uploader, List<String> backlog, int capacity, Ticker ticker, EventLog log) {
        this.uploader = uploader;
        this.backlog = List.copyOf(backlog);
        this.ticker = ticker;
        this.log = log;
        this.queue = new ArrayBlockingQueue<>(capacity);
        this.worker = new Thread(this::loop, "upload");
        this.worker.start();
    }

    @Override
    public void submit(String sha256) {
        put(sha256);
    }

    private void put(String item) {
        try {
            while (!queue.offer(item, 1, TimeUnit.SECONDS)) {
                failIfDead();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new Uploads.UploadsFailedException(e);
        }
        failIfDead();
    }

    private void failIfDead() {
        if (fatal != null) {
            throw new Uploads.UploadsFailedException(fatal);
        }
        if (!worker.isAlive()) {
            throw new Uploads.UploadsFailedException(new IllegalStateException("thread di invio terminato"));
        }
    }

    private void loop() {
        try {
            for (String sha256 : backlog) {
                send(sha256);
            }
            while (true) {
                String sha256 = queue.take();
                if (END.equals(sha256)) {
                    return;
                }
                send(sha256);
            }
        } catch (Throwable t) {
            fatal = t;
            log.event("unexpected", null, null, "thread di invio fermato: " + t);
        }
    }

    private void send(String sha256) {
        long start = ticker.nanoTime();
        try {
            switch (uploader.upload(sha256)) {
                case UPLOADED -> uploaded++;
                case FAILED -> failed++;
                default -> {
                }
            }
        } catch (RuntimeException e) {
            failed++;
            log.event("unexpected", null, sha256, "invio fallito: " + e);
        }
        nanos += ticker.nanoTime() - start;
    }

    @Override
    public Stats finish() {
        try {
            if (worker.isAlive() && fatal == null) {
                put(END);
            }
            worker.join();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new Uploads.UploadsFailedException(e);
        } catch (Uploads.UploadsFailedException ignored) {
            // il thread è già fermo: si riporta l'errore originale qui sotto
        }
        if (fatal != null) {
            throw new Uploads.UploadsFailedException(fatal);
        }
        return new Stats(uploaded, failed, nanos);
    }
}
