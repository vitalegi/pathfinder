package it.vitalegi.pathfinder.service;

import io.quarkus.runtime.StartupEvent;
import it.vitalegi.pathfinder.constant.SortDirection;
import it.vitalegi.pathfinder.dto.MediaSummaryDto;
import it.vitalegi.pathfinder.dto.PageResponse;
import it.vitalegi.pathfinder.model.Media;
import it.vitalegi.pathfinder.repository.MediaAssetRepository;
import it.vitalegi.pathfinder.repository.MediaRepository;
import it.vitalegi.pathfinder.repository.PurgedMediaRepository;
import it.vitalegi.pathfinder.util.BadCursorException;
import it.vitalegi.pathfinder.util.CursorCodec;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import org.jboss.logging.Logger;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Cestino: un media eliminato sparisce dall'app ma resta in tabella ({@code deleted_at}) per
 * {@link #RETENTION}; poi, o prima a richiesta, si elimina definitivamente: righe, file degli asset e memoria dello
 * sha256 in {@code purged_media}, così l'ingestion non lo ricarica. Nessuno scheduler: i media scaduti si eliminano
 * all'avvio e a ogni apertura del Cestino.
 */
@ApplicationScoped
public class MediaTrashService {

    public static final Duration RETENTION = Duration.ofDays(30);
    private static final int DEFAULT_PAGE_SIZE = 60;
    private static final int MAX_PAGE_SIZE = 200;

    @Inject
    Logger log;
    @Inject
    Clock clock;
    @Inject
    MediaRepository mediaRepository;
    @Inject
    MediaAssetRepository mediaAssetRepository;
    @Inject
    PurgedMediaRepository purgedMediaRepository;
    @Inject
    MediaService mediaService;
    @Inject
    MediaFileStore mediaFileStore;

    void onStart(@Observes StartupEvent event) {
        try {
            purgeExpired(clock.instant());
        } catch (RuntimeException e) {
            log.error("Cannot purge the expired media of the trash", e);
        }
    }

    /** Sposta i media nel Cestino; quelli già nel Cestino mantengono la data della prima eliminazione. */
    @Transactional
    public void delete(List<UUID> mediaIds) {
        mediaRepository.softDelete(mediaIds, clock.instant());
    }

    @Transactional
    public void restore(List<UUID> mediaIds) {
        mediaRepository.restore(mediaIds);
    }

    /** Media nel Cestino, dall'ultimo eliminato; prima elimina definitivamente quelli scaduti. */
    public PageResponse<MediaSummaryDto> trash(String cursor, Integer pageSize) {
        purgeExpired(clock.instant());

        Instant cursorDeletedAt = null;
        UUID cursorMediaId = null;
        if (cursor != null && !cursor.isBlank()) {
            var decoded = CursorCodec.decode(cursor);
            if (!decoded.sortDir().equals(SortDirection.DESC)) {
                throw new BadCursorException("Cursor isn't compatible with the trash");
            }
            cursorDeletedAt = decoded.takenAt();
            cursorMediaId = decoded.mediaId();
        }
        int size = pageSize == null ? DEFAULT_PAGE_SIZE : Math.min(Math.max(pageSize, 1), MAX_PAGE_SIZE);
        var rows = mediaRepository.findTrash(cursorDeletedAt, cursorMediaId, size + 1);

        var hasMore = rows.size() > size;
        var page = hasMore ? rows.subList(0, size) : rows;
        String nextCursor = null;
        if (hasMore) {
            var last = page.getLast();
            nextCursor = CursorCodec.encode(SortDirection.DESC, last.deletedAt(), last.mediaId());
        }
        return new PageResponse<>(mediaService.toSummaries(page), nextCursor);
    }

    /** Elimina definitivamente i media indicati che sono nel Cestino; gli altri vengono ignorati. */
    public void purge(List<UUID> mediaIds) {
        mediaRepository.findDeletedByIds(mediaIds).forEach(this::purgeMedia);
    }

    /** Elimina definitivamente i media nel Cestino da più di {@link #RETENTION}. */
    public void purgeExpired(Instant now) {
        var expired = mediaRepository.findDeletedBefore(now.minus(RETENTION));
        if (!expired.isEmpty()) {
            log.infof("Purging %d expired media from the trash", expired.size());
        }
        expired.forEach(this::purgeMedia);
    }

    private void purgeMedia(Media media) {
        var storagePaths = mediaAssetRepository.findByMediaIds(List.of(media.mediaId())).stream() //
                .map(a -> a.storagePath()).toList();
        // Prima le righe (asset, tag e pics of the day vanno in cascata), poi i file: se la cancellazione di un file
        // fallisce resta solo un file orfano, mai un media senza file.
        deleteRows(media);
        mediaFileStore.deleteUnused(storagePaths);
        log.infof("Purged media %s (%s)", media.mediaId(), media.filename());
    }

    @Transactional
    void deleteRows(Media media) {
        mediaRepository.deleteById(media.mediaId());
        purgedMediaRepository.insert(media.sha256(), clock.instant());
    }
}
