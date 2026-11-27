package it.vitalegi.pathfinder.ingestion.testutil;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

public final class TestClock {
    public static final Clock FIXED = Clock.fixed(Instant.parse("2026-11-27T10:00:00Z"), ZoneOffset.UTC);

    private TestClock() {
    }
}
