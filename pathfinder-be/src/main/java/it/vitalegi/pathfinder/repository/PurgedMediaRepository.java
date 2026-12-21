package it.vitalegi.pathfinder.repository;

import it.vitalegi.pathfinder.mapper.PurgedMediaMapper;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.time.Instant;

/**
 * Contenuti eliminati definitivamente: l'ingestion che ritrova lo stesso sha256 non lo rimette in galleria.
 */
@ApplicationScoped
public class PurgedMediaRepository {

    @Inject
    PurgedMediaMapper mapper;

    public void insert(String sha256, Instant purgedAt) {
        mapper.insert(sha256, purgedAt);
    }

    public boolean isPurged(String sha256) {
        return mapper.exists(sha256);
    }

    public void deleteAll() {
        mapper.deleteAll();
    }
}
