package it.vitalegi.pathfinder.config;

import jakarta.enterprise.inject.Produces;
import jakarta.inject.Singleton;

import java.time.Clock;

/** Orologio dell'applicazione: iniettato dove il tempo conta, così i test possono fissarlo. */
public class ClockProducer {

    @Produces
    @Singleton
    Clock clock() {
        return Clock.systemUTC();
    }
}
