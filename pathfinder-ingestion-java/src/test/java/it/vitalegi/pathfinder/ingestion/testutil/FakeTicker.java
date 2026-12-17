package it.vitalegi.pathfinder.ingestion.testutil;

import it.vitalegi.pathfinder.ingestion.log.Ticker;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicLong;

/** Tempo monotono che avanza solo quando lo fa avanzare il test (o un fake). */
public class FakeTicker implements Ticker {

    private final AtomicLong nanos = new AtomicLong();

    public void advance(Duration d) {
        nanos.addAndGet(d.toNanos());
    }

    @Override
    public long nanoTime() {
        return nanos.get();
    }
}
