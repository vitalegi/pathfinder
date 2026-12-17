package it.vitalegi.pathfinder.ingestion.log;

/** Tempo monotono per misurare le durate (nei test si fa avanzare a mano). */
@FunctionalInterface
public interface Ticker {

    Ticker SYSTEM = System::nanoTime;

    long nanoTime();
}
