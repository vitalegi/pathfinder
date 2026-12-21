package it.vitalegi.pathfinder.repository;

import it.vitalegi.pathfinder.constant.MediaAssetType;
import it.vitalegi.pathfinder.dto.AddMediaAssetDto;
import it.vitalegi.pathfinder.dto.MediaAssetDto;
import it.vitalegi.pathfinder.mapper.MediaAssetMapper;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.util.List;
import java.util.UUID;

@ApplicationScoped
public class MediaAssetRepository {

    @Inject
    MediaAssetMapper mapper;

    public void insert(AddMediaAssetDto dto) {
        mapper.insert(dto);
    }

    public void update(UUID mediaAssetId, AddMediaAssetDto dto) {
        mapper.update(mediaAssetId, dto);
    }

    public void deleteById(UUID mediaAssetId) {
        mapper.deleteById(mediaAssetId);
    }

    public void deleteByMediaId(UUID mediaId) {
        mapper.deleteByMediaId(mediaId);
    }

    /** Asset dei media indicati, senza URL firmato. */
    public List<MediaAssetDto> findByMediaIds(List<UUID> mediaIds) {
        if (mediaIds.isEmpty()) {
            return List.of();
        }
        return mapper.findByMediaIds(mediaIds);
    }

    public List<MediaAssetDto> findByMediaIdsAndType(List<UUID> mediaIds, MediaAssetType type) {
        if (mediaIds.isEmpty()) {
            return List.of();
        }
        return mapper.findByMediaIdsAndType(mediaIds, type);
    }

    /** Il file è ancora usato da almeno un asset. */
    public boolean isStoragePathUsed(String storagePath) {
        return mapper.countByStoragePath(storagePath) > 0;
    }
}
