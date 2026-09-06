package it.vitalegi.pathfinder.service;

import io.quarkus.test.junit.QuarkusTest;
import it.vitalegi.pathfinder.constant.MediaAssetType;
import it.vitalegi.pathfinder.constant.MediaType;
import it.vitalegi.pathfinder.constant.SortDirection;
import it.vitalegi.pathfinder.dto.MediaSearchRequestDto;
import it.vitalegi.pathfinder.entity.MediaAssetEntity;
import it.vitalegi.pathfinder.entity.MediaEntity;
import it.vitalegi.pathfinder.mapper.MediaAssetMapper;
import jakarta.inject.Inject;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@QuarkusTest
class MediaServiceTest {

    @Inject
    MediaService mediaService;

    @Inject
    MediaAssetMapper mediaAssetMapper;

    private final List<UUID> insertedMediaIds = new ArrayList<>();

    @AfterEach
    void cleanup() {
        insertedMediaIds.forEach(id -> mediaService.deleteMediaById(id));
        insertedMediaIds.clear();
    }

    @Test
    void search_filterByType_returnsOnlyRequiredType() {
        UUID imageId = insertMedia(MediaType.IMAGE, "foto.jpg", Instant.parse("2024-06-01T10:00:00Z"));
        UUID videoId = insertMedia(MediaType.VIDEO, "video.mp4", Instant.parse("2024-06-02T10:00:00Z"));

        insertAsset(imageId, MediaAssetType.PREVIEW, MediaType.IMAGE, "preview/" + imageId + ".jpg");
        insertAsset(videoId, MediaAssetType.PREVIEW, MediaType.IMAGE, "preview/" + videoId + ".jpg");

        var request = new MediaSearchRequestDto(null, MediaType.IMAGE.name(), null, null, null, null, null, null, null, null, null, null, SortDirection.DESC, null, null);

        var result = mediaService.search(request);

        assertEquals(1, result.items().size());
        var item1 = result.items().getFirst();
        assertEquals(imageId, item1.mediaId());
        assertNotNull(item1.assets().getFirst().previewUrl());
        assertTrue(item1.assets().getFirst().previewUrl().contains("preview/" + imageId));
        assertNull(result.cursor());
    }

    private UUID insertMedia(MediaType type, String filename, Instant takenAt) {
        var media = new MediaEntity();
        media.setMediaId(UUID.randomUUID());
        media.setFilename(filename);
        media.setType(type.name());
        media.setSizeBytes(1_000L);
        media.setContentType(type.equals("IMAGE") ? "image/jpeg" : "video/mp4");
        media.setTakenAt(takenAt);
        media.setCreateDate(Instant.now());
        media.setLastUpdated(Instant.now());
        mediaService.save(media);
        insertedMediaIds.add(media.getMediaId());
        return media.getMediaId();
    }

    private void insertAsset(UUID mediaId, MediaAssetType mediaAssetType, MediaType type, String storagePath) {
        var asset = new MediaAssetEntity();
        asset.setMediaAssetId(UUID.randomUUID());
        asset.setMediaId(mediaId);
        asset.setMediaAssetType(mediaAssetType.name());
        asset.setType(type.name());
        asset.setSizeBytes(500L);
        asset.setContentType("image/jpeg");
        asset.setStoragePath(storagePath);
        mediaAssetMapper.insert(asset);
    }
}