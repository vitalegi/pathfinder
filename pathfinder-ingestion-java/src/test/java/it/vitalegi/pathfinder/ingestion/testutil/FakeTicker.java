package it.vitalegi.pathfinder.ingestion.testutil;

import it.vitalegi.pathfinder.ingestion.log.Ticker;

import java.time.Duration;

/** Tempo monotono che avanza solo quando lo fa avanzare il test (o un fake). */
public class FakeTicker implements Ticker {

    private long nanos;

    public void advance(Duration d) {
        nanos += d.toNanos();
    }

    @Override
    public long nanoTime() {
        return nanos;
    }
}
