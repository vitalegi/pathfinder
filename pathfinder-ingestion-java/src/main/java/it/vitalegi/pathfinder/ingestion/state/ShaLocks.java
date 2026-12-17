package it.vitalegi.pathfinder.ingestion.state;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Un lock per sha256, condiviso da preparazione e invio: mentre un thread aggiorna stato e manifest di un media
 * l'altro non li tocca. I due thread si aspettano solo sullo stesso contenuto (file duplicati), quindi di rado.
 */
public final class ShaLocks {

    private final ConcurrentHashMap<String, ReentrantLock> locks = new ConcurrentHashMap<>();

    public ReentrantLock of(String sha256) {
        return locks.computeIfAbsent(sha256, k -> new ReentrantLock());
    }
}
