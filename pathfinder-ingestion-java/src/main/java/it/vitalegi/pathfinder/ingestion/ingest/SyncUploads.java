package it.vitalegi.pathfinder.ingestion.ingest;

import it.vitalegi.pathfinder.ingestion.log.Ticker;

/** Invia subito, nel thread della preparazione. */
public final class SyncUploads implements Uploads {

    private final Uploader uploader;
    private final Ticker ticker;
    private int uploaded;
    private int failed;
    private long nanos;

    public SyncUploads(Uploader uploader, Ticker ticker) {
        this.uploader = uploader;
        this.ticker = ticker;
    }

    @Override
    public void submit(String sha256) {
        long start = ticker.nanoTime();
        switch (uploader.upload(sha256)) {
            case UPLOADED -> uploaded++;
            case FAILED -> failed++;
            default -> {
            }
        }
        nanos += ticker.nanoTime() - start;
    }

    @Override
    public Stats finish() {
        return new Stats(uploaded, failed, nanos);
    }
}
