package it.vitalegi.pathfinder.repository;

import it.vitalegi.pathfinder.mapper.MediaMapCellRow;
import it.vitalegi.pathfinder.dto.AddMediaDto;
import it.vitalegi.pathfinder.dto.MediaDto;
import it.vitalegi.pathfinder.mapper.MediaMapper;
import it.vitalegi.pathfinder.model.Media;
import it.vitalegi.pathfinder.model.MediaSearchCriteria;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@ApplicationScoped
public class MediaRepository {

    @Inject
    MediaMapper mapper;

    public Optional<Media> findBySha256(String sha256) {
        return Optional.ofNullable(mapper.findBySha256(sha256));
    }

    public Optional<Media> findById(UUID mediaId) {
        return Optional.ofNullable(mapper.findById(mediaId));
    }

    /** Il primo media fuori dal Cestino da `from` in poi, ripartendo dall'inizio dopo l'ultimo. */
    public Optional<Media> findFirstFromWrapping(UUID from) {
        return Optional.ofNullable(mapper.findFirstFrom(from)).or(() -> Optional.ofNullable(mapper.findFirst()));
    }

    public void markInteresting(List<UUID> mediaIds, Instant at) {
        if (!mediaIds.isEmpty()) {
            mapper.markInteresting(mediaIds, at);
        }
    }

    public void unmarkInteresting(List<UUID> mediaIds) {
        if (!mediaIds.isEmpty()) {
            mapper.unmarkInteresting(mediaIds);
        }
    }

    public void softDelete(List<UUID> mediaIds, Instant deletedAt) {
        if (!mediaIds.isEmpty()) {
            mapper.softDelete(mediaIds, deletedAt);
        }
    }

    public void restore(List<UUID> mediaIds) {
        if (!mediaIds.isEmpty()) {
            mapper.restore(mediaIds);
        }
    }

    public List<Media> findVisibleByIds(List<UUID> mediaIds) {
        return mediaIds.isEmpty() ? List.of() : mapper.findVisibleByIds(mediaIds);
    }

    public List<Media> findDeletedByIds(List<UUID> mediaIds) {
        return mediaIds.isEmpty() ? List.of() : mapper.findDeletedByIds(mediaIds);
    }

    public List<Media> findDeletedBefore(Instant before) {
        return mapper.findDeletedBefore(before);
    }

    public List<Media> findTrash(Instant cursorDeletedAt, UUID cursorMediaId, int limit) {
        return mapper.findTrash(cursorDeletedAt, cursorMediaId, limit);
    }

    public void updateTakenAt(UUID mediaId, Instant takenAt) {
        mapper.updateTakenAt(mediaId, takenAt);
    }

    public void updateGps(UUID mediaId, Double latitude, Double longitude, Double altitude) {
        mapper.updateGps(mediaId, latitude, longitude, altitude);
    }

    public void insert(AddMediaDto media) {
        mapper.insert(media);
    }

    public void update(UUID mediaId, AddMediaDto media) {
        mapper.update(mediaId, media);
    }

    public void deleteById(UUID mediaId) {
        mapper.deleteById(mediaId);
    }

    public void deleteAll() {
        mapper.deleteAll();
    }

    public List<MediaDto> findByMediaIds(List<UUID> mediaIds) {
        if (mediaIds.isEmpty()) {
            return List.of();
        }
        return mapper.findByMediaIds(mediaIds);
    }

    public List<Media> search(MediaSearchCriteria criteria) {
        return mapper.search(criteria);
    }

    public List<MediaMapCellRow> mapCells(MediaSearchCriteria criteria) {
        return mapper.mapCells(criteria);
    }
}
