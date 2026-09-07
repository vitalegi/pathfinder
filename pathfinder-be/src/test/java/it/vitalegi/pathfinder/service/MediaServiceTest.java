package it.vitalegi.pathfinder.service;

import io.quarkus.test.junit.QuarkusTest;
import it.vitalegi.pathfinder.constant.MediaAssetType;
import it.vitalegi.pathfinder.constant.MediaTagValueType;
import it.vitalegi.pathfinder.constant.Kind;
import it.vitalegi.pathfinder.constant.SortDirection;
import it.vitalegi.pathfinder.constant.TagSourceType;
import it.vitalegi.pathfinder.dto.MediaSearchRequestDto;
import it.vitalegi.pathfinder.dto.MediaSummaryDto;
import it.vitalegi.pathfinder.entity.MediaAssetEntity;
import it.vitalegi.pathfinder.entity.MediaEntity;
import it.vitalegi.pathfinder.entity.MediaTagValueEntity;
import it.vitalegi.pathfinder.entity.TagEntity;
import it.vitalegi.pathfinder.mapper.MediaAssetMapper;
import it.vitalegi.pathfinder.mapper.MediaTagValueMapper;
import it.vitalegi.pathfinder.mapper.TagMapper;
import it.vitalegi.pathfinder.util.CursorCodec;
import jakarta.inject.Inject;
import jakarta.ws.rs.BadRequestException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@QuarkusTest
class MediaServiceTest {

    @Inject
    MediaService mediaService;

    @Inject
    MediaAssetMapper mediaAssetMapper;

    @Inject
    TagMapper tagMapper;

    @Inject
    MediaTagValueMapper mediaTagValueMapper;

    private final List<UUID> insertedMediaIds = new ArrayList<>();
    private final List<UUID> insertedTagIds = new ArrayList<>();

    @AfterEach
    void cleanup() {
        insertedMediaIds.forEach(id -> mediaService.deleteMediaById(id));
        insertedMediaIds.clear();
        insertedTagIds.forEach(id -> tagMapper.deleteById(id));
        insertedTagIds.clear();
    }

    @Test
    void search_mediaAsset_presignedUrlAreGenerated() {
        var media = insertMedia(Kind.IMAGE, "a.jpg", Instant.parse("2024-01-01T00:00:00Z"));

        var asset = new MediaAssetEntity();
        asset.setMediaAssetId(UUID.randomUUID());
        asset.setMediaId(media);
        asset.setMediaAssetType(MediaAssetType.THUMB_SMALL);
        asset.setAssetKind(Kind.IMAGE);
        asset.setSizeBytes(500L);
        asset.setContentType("image/jpeg");
        asset.setStoragePath("sample1.png");
        asset.setWidth(100);
        asset.setHeight(200);

        mediaAssetMapper.insert(asset);

        var request = new MediaSearchRequestDto(null, null, null, null, null, null, null, null, null, null, null, null, null, null, 2);

        var result = mediaService.search(request);

        assertEquals(1, result.items().size());
        var assets = result.items().getFirst().assets();
        assertEquals(1, assets.size());
        var actual = assets.getFirst();

        assertEquals(media, actual.mediaId());
        assertNotNull(actual.mediaAssetId());
        assertEquals(MediaAssetType.THUMB_SMALL, actual.mediaAssetType());
        assertEquals(Kind.IMAGE, actual.assetKind());
        assertEquals(100, actual.width());
        assertEquals(200, actual.height());
        assertEquals(500L, actual.sizeBytes());
        assertEquals("image/jpeg", actual.contentType());
        assertEquals("sample1.png", actual.storagePath());
        assertNotNull(actual.previewUrl());
        assertTrue(actual.previewUrl().contains("sample1.png"));
        assertTrue(actual.previewUrl().contains("X-Amz-Signature"));
    }

    @Test
    void search_filterByType_returnsOnlyRequiredType() {
        var imageId = insertMedia(Kind.IMAGE, "foto.jpg", Instant.parse("2024-06-01T10:00:00Z"));
        var videoId = insertMedia(Kind.VIDEO, "video.mp4", Instant.parse("2024-06-02T10:00:00Z"));

        insertAsset(imageId, MediaAssetType.PREVIEW, Kind.IMAGE, "preview/" + imageId + ".jpg");
        insertAsset(videoId, MediaAssetType.PREVIEW, Kind.IMAGE, "preview/" + videoId + ".jpg");

        var request = new MediaSearchRequestDto(null, Kind.IMAGE, null, null, null, null, null, null, null, null, null, null, SortDirection.DESC, null, null);

        var result = mediaService.search(request);

        assertEquals(1, result.items().size());
        var item1 = result.items().getFirst();
        assertEquals(imageId, item1.mediaId());
        assertNotNull(item1.assets().getFirst().previewUrl());
        assertTrue(item1.assets().getFirst().previewUrl().contains("preview/" + imageId));
        assertNull(result.cursor());
    }

    @Test
    void search_nullType_returnsAllTypes() {
        var imageId = insertMedia(Kind.IMAGE, "foto.jpg", Instant.parse("2024-06-01T10:00:00Z"));
        var videoId = insertMedia(Kind.VIDEO, "video.mp4", Instant.parse("2024-06-02T10:00:00Z"));

        insertAsset(imageId, MediaAssetType.THUMB_SMALL, Kind.IMAGE, "sample1.png");
        insertAsset(videoId, MediaAssetType.THUMB_SMALL, Kind.IMAGE, "sample2.png");

        var request = new MediaSearchRequestDto(null, null, null, null, null, null, null, null, null, null, null, null, SortDirection.DESC, null, null);

        var result = mediaService.search(request);

        assertEquals(2, result.items().size());
        var returnedIds = result.items().stream().map(MediaSummaryDto::mediaId).toList();
        assertTrue(returnedIds.contains(imageId));
        assertTrue(returnedIds.contains(videoId));
    }

    @Test
    void search_cursorPresent_nextCursorHasCorrectValue() {
        var oldest = insertMedia(Kind.IMAGE, "a.jpg", Instant.parse("2024-01-01T00:00:00Z"));

        var middle = insertMedia(Kind.IMAGE, "b.jpg", Instant.parse("2024-01-02T00:00:00Z"));
        insertAsset(middle, MediaAssetType.THUMB_SMALL, Kind.IMAGE, "sample1.png");

        var newest = insertMedia(Kind.IMAGE, "c.jpg", Instant.parse("2024-01-03T00:00:00Z"));
        insertAsset(newest, MediaAssetType.THUMB_SMALL, Kind.IMAGE, "sample2.png");

        var request = new MediaSearchRequestDto(null, null, null, null, null, null, null, null, null, null, null, null, SortDirection.DESC, null, 2);

        var result = mediaService.search(request);

        assertEquals(2, result.items().size());
        assertEquals(newest, result.items().get(0).mediaId());
        assertEquals(middle, result.items().get(1).mediaId());
        assertNotNull(result.cursor());

        var decoded = CursorCodec.decode(result.cursor());
        assertEquals(Instant.parse("2024-01-02T00:00:00Z"), decoded.takenAt());
        assertEquals(middle, decoded.mediaId());
    }

    @Test
    void search_cursorConsumesAllRemainingMedia_nextCursorIsNull() {
        var oldest = insertMedia(Kind.IMAGE, "a.jpg", Instant.parse("2024-01-01T00:00:00Z"));
        insertAsset(oldest, MediaAssetType.THUMB_SMALL, Kind.IMAGE, "sample1.png");
        var id1 = insertMedia(Kind.IMAGE, "b.jpg", Instant.parse("2024-01-02T00:00:00Z"));
        insertAsset(id1, MediaAssetType.THUMB_SMALL, Kind.IMAGE, "sample2.png");
        var id2 = insertMedia(Kind.IMAGE, "c.jpg", Instant.parse("2024-01-03T00:00:00Z"));
        insertAsset(id2, MediaAssetType.THUMB_SMALL, Kind.IMAGE, "sample3.png");

        var firstPageRequest = new MediaSearchRequestDto(null, null, null, null, null, null, null, null, null, null, null, null, SortDirection.DESC, null, 2);
        var firstPage = mediaService.search(firstPageRequest);
        assertNotNull(firstPage.cursor());

        var secondPageRequest = new MediaSearchRequestDto(null, null, null, null, null, null, null, null, null, null, null, null, SortDirection.DESC, firstPage.cursor(), 2);
        var secondPage = mediaService.search(secondPageRequest);

        assertEquals(1, secondPage.items().size());
        assertEquals(oldest, secondPage.items().getFirst().mediaId());
        assertNull(secondPage.cursor());
    }

    @Test
    void search_noTagFilter_returnsAllMedia() {
        var id1 = insertMedia(Kind.IMAGE, "a.jpg", Instant.parse("2024-01-01T00:00:00Z"));
        insertAsset(id1, MediaAssetType.THUMB_SMALL, Kind.IMAGE, "sample1.png");
        var id2 = insertMedia(Kind.IMAGE, "b.jpg", Instant.parse("2024-01-02T00:00:00Z"));
        insertAsset(id2, MediaAssetType.THUMB_SMALL, Kind.IMAGE, "sample2.png");

        var request = new MediaSearchRequestDto(null, null, null, null, null, null, null, null, null, null, null, null, SortDirection.DESC, null, null);

        var result = mediaService.search(request);

        assertEquals(2, result.items().size());
    }

    @Test
    void search_singleTagFilter_returnsOnlyMatchingMedia() {
        var mediaWithTag = insertMedia(Kind.IMAGE, "a.jpg", Instant.parse("2024-01-01T00:00:00Z"));
        insertMedia(Kind.IMAGE, "b.jpg", Instant.parse("2024-01-02T00:00:00Z"));
        insertAsset(mediaWithTag, MediaAssetType.THUMB_SMALL, Kind.IMAGE, "sample1.png");

        var personTagId = insertTag(TagSourceType.USER, "Persona", "Persona");
        insertMediaTagValue(mediaWithTag, personTagId, MediaTagValueType.USER_INPUT, "Marco");

        var tagFilters = List.of(new MediaSearchRequestDto.TagFilterDto(personTagId, List.of("Marco")));
        var request = new MediaSearchRequestDto(tagFilters, null, null, null, null, null, null, null, null, null, null, null, SortDirection.DESC, null, null);

        var result = mediaService.search(request);

        assertEquals(1, result.items().size());
        assertEquals(mediaWithTag, result.items().getFirst().mediaId());
    }

    @Test
    void search_twoTagFilters_returnsMediaMatchingBothTags() {
        var mediaMatchingBoth = insertMedia(Kind.IMAGE, "a.jpg", Instant.parse("2024-01-01T00:00:00Z"));
        insertAsset(mediaMatchingBoth, MediaAssetType.THUMB_SMALL, Kind.IMAGE, "sample1.png");
        var mediaMatchingOnlyPerson = insertMedia(Kind.IMAGE, "b.jpg", Instant.parse("2024-01-02T00:00:00Z"));
        insertAsset(mediaMatchingOnlyPerson, MediaAssetType.THUMB_SMALL, Kind.IMAGE, "sample2.png");
        var mediaMatchingOnlyLocation = insertMedia(Kind.IMAGE, "c.jpg", Instant.parse("2024-01-03T00:00:00Z"));
        insertAsset(mediaMatchingOnlyLocation, MediaAssetType.THUMB_SMALL, Kind.IMAGE, "sample3.png");

        var personTagId = insertTag(TagSourceType.USER, "Persona", "Persona");
        var locationTagId = insertTag(TagSourceType.USER, "Luogo", "Luogo");

        insertMediaTagValue(mediaMatchingBoth, personTagId, MediaTagValueType.USER_INPUT, "Marco");
        insertMediaTagValue(mediaMatchingBoth, locationTagId, MediaTagValueType.USER_INPUT, "Roma");
        insertMediaTagValue(mediaMatchingOnlyPerson, personTagId, MediaTagValueType.USER_INPUT, "Marco");
        insertMediaTagValue(mediaMatchingOnlyLocation, locationTagId, MediaTagValueType.USER_INPUT, "Roma");

        var tagFilters = List.of(
                new MediaSearchRequestDto.TagFilterDto(personTagId, List.of("Marco")),
                new MediaSearchRequestDto.TagFilterDto(locationTagId, List.of("Roma"))
        );
        var request = new MediaSearchRequestDto(tagFilters, null, null, null, null, null, null, null, null, null, null, null, SortDirection.DESC, null, null);

        var result = mediaService.search(request);

        assertEquals(1, result.items().size());
        assertEquals(mediaMatchingBoth, result.items().getFirst().mediaId());
    }

    @Test
    void search_tagFilterWithoutValues_throwsBadRequest() {
        var personTagId = insertTag(TagSourceType.USER, "Persona", "Persona");
        var tagFilters = List.of(new MediaSearchRequestDto.TagFilterDto(personTagId, List.of()));
        var request = new MediaSearchRequestDto(tagFilters, null, null, null, null, null, null, null, null, null, null, null, SortDirection.DESC, null, null);

        assertThrows(BadRequestException.class, () -> mediaService.search(request));
    }

    private UUID insertMedia(Kind type, String filename, Instant takenAt) {
        var media = new MediaEntity();
        media.setMediaId(UUID.randomUUID());
        media.setFilename(filename);
        media.setKind(type);
        media.setSizeBytes(1_000L);
        media.setContentType(type.equals(Kind.IMAGE) ? "image/jpeg" : "video/mp4");
        media.setTakenAt(takenAt);
        media.setCreateDate(Instant.now());
        media.setLastUpdated(Instant.now());
        media.setSha256(UUID.randomUUID().toString());
        mediaService.save(media);
        insertedMediaIds.add(media.getMediaId());
        return media.getMediaId();
    }

    private void insertAsset(UUID mediaId, MediaAssetType mediaAssetType, Kind type, String storagePath) {
        var asset = new MediaAssetEntity();
        asset.setMediaAssetId(UUID.randomUUID());
        asset.setMediaId(mediaId);
        asset.setMediaAssetType(mediaAssetType);
        asset.setAssetKind(type);
        asset.setSizeBytes(500L);
        asset.setContentType("image/jpeg");
        asset.setStoragePath(storagePath);
        mediaAssetMapper.insert(asset);
    }

    private UUID insertTag(TagSourceType source, String namespace, String name) {
        var tag = new TagEntity();
        tag.setTagId(UUID.randomUUID());
        tag.setSource(source);
        tag.setNamespace(namespace);
        tag.setName(name);
        tagMapper.insert(tag);
        insertedTagIds.add(tag.getTagId());
        return tag.getTagId();
    }

    private void insertMediaTagValue(UUID mediaId, UUID tagId, MediaTagValueType type, String value) {
        var mediaTagValue = new MediaTagValueEntity();
        mediaTagValue.setMediaTagId(UUID.randomUUID());
        mediaTagValue.setMediaId(mediaId);
        mediaTagValue.setTagId(tagId);
        mediaTagValue.setEntrySource(type);
        mediaTagValue.setValue(value);
        mediaTagValueMapper.insert(mediaTagValue);
    }
}