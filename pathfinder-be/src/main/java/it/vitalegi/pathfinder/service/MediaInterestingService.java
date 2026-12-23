package it.vitalegi.pathfinder.service;

import it.vitalegi.pathfinder.repository.MediaRepository;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;

import java.time.Clock;
import java.util.List;
import java.util.UUID;

/**
 * Social (issue #76): media segnati come "interessanti", i candidati per un post. Il segno sta sul media
 * ({@code media.interesting_at}) ed è uguale per tutti gli utenti.
 */
@ApplicationScoped
public class MediaInterestingService {

    @Inject
    Clock clock;
    @Inject
    MediaRepository mediaRepository;

    /** Segna i media; quelli già segnati tengono la data del primo segno. */
    @Transactional
    public void mark(List<UUID> mediaIds) {
        mediaRepository.markInteresting(mediaIds, clock.instant());
    }

    @Transactional
    public void unmark(List<UUID> mediaIds) {
        mediaRepository.unmarkInteresting(mediaIds);
    }
}
