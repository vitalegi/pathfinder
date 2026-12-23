package it.vitalegi.pathfinder.service;

import io.quarkus.test.junit.QuarkusTest;
import it.vitalegi.pathfinder.constant.Kind;
import it.vitalegi.pathfinder.constant.MediaAssetType;
import it.vitalegi.pathfinder.constant.MediaTagValueType;
import it.vitalegi.pathfinder.constant.SortDirection;
import it.vitalegi.pathfinder.constant.TagSourceType;
import it.vitalegi.pathfinder.dto.AddMediaAssetDto;
import it.vitalegi.pathfinder.dto.MediaSearchRequestDto;
import it.vitalegi.pathfinder.dto.MediaSummaryDto;
import it.vitalegi.pathfinder.dto.MediaTagValueDto;
import it.vitalegi.pathfinder.repository.MediaAssetRepository;
import it.vitalegi.pathfinder.repository.MediaRepository;
import it.vitalegi.pathfinder.repository.MediaTagValueRepository;
import it.vitalegi.pathfinder.repository.TagRepository;
import it.vitalegi.pathfinder.util.CursorCodec;
import it.vitalegi.pathfinder.util.MediaUtil;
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
    MediaRepository mediaRepository;
    @Inject
    MediaAssetRepository mediaAssetRepository;
    @Inject
    TagRepository tagRepository;
    @Inject
    MediaTagValueRepository mediaTagValueRepository;
    @Inject
    MediaUtil mediaUtil;

    private final List<UUID> insertedMediaIds = new ArrayList<>();
    private final List<UUID> insertedTagIds = new ArrayList<>();

    @AfterEach
    void cleanup() {
        insertedMediaIds.forEach(id -> mediaService.deleteMediaById(id));
        insertedMediaIds.clear();
        insertedTagIds.forEach(id -> tagRepository.deleteById(id));
        insertedTagIds.clear();
    }

    @Test
    void search_mediaAsset_presignedUrlAreGenerated() {
        var media = insertMedia(Kind.IMAGE, "a.jpg", Instant.parse("2024-01-01T00:00:00Z"));

        var asset = AddMediaAssetDto.builder() //
                .mediaAssetId(UUID.randomUUID()) //
                .mediaId(media) //
                .mediaAssetType(MediaAssetType.THUMB_SMALL) //
                .assetKind(Kind.IMAGE) //
                .width(100) //
                .height(200) //
                .sizeBytes(500L) //
                .contentType("image/jpeg") //
                .storagePath("sample1.png") //
                .build();

        mediaAssetRepository.insert(asset);

        var request = new MediaSearchRequestDto(null, null, null, null, null, null, null, null, null, null, null, null, null, null, 2, null, null, null, null);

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
        assertNotNull(actual.url());
        assertTrue(actual.url().contains("sample1.png"));
    }

    @Test
    void search_filterByType_returnsOnlyRequiredType() {
        var imageId = insertMedia(Kind.IMAGE, "foto.jpg", Instant.parse("2024-06-01T10:00:00Z"));
        var videoId = insertMedia(Kind.VIDEO, "video.mp4", Instant.parse("2024-06-02T10:00:00Z"));

        insertAsset(imageId, MediaAssetType.PREVIEW, Kind.IMAGE, "preview/" + imageId + ".jpg");
        insertAsset(videoId, MediaAssetType.PREVIEW, Kind.IMAGE, "preview/" + videoId + ".jpg");

        var request = new MediaSearchRequestDto(null, List.of(Kind.IMAGE), null, null, null, null, null, null, null, null, null, null, SortDirection.DESC, null, null, null, null, null, null);

        var result = mediaService.search(request);

        assertEquals(1, result.items().size());
        var item1 = result.items().getFirst();
        assertEquals(imageId, item1.mediaId());
        assertNotNull(item1.assets().getFirst().url());
        assertTrue(item1.assets().getFirst().url().contains("preview/" + imageId));
        assertNull(result.cursor());
    }

    @Test
    void search_nullType_returnsAllTypes() {
        var imageId = insertMedia(Kind.IMAGE, "foto.jpg", Instant.parse("2024-06-01T10:00:00Z"));
        var videoId = insertMedia(Kind.VIDEO, "video.mp4", Instant.parse("2024-06-02T10:00:00Z"));

        insertAsset(imageId, MediaAssetType.THUMB_SMALL, Kind.IMAGE, "sample1.png");
        insertAsset(videoId, MediaAssetType.THUMB_SMALL, Kind.IMAGE, "sample2.png");

        var request = new MediaSearchRequestDto(null, null, null, null, null, null, null, null, null, null, null, null, SortDirection.DESC, null, null, null, null, null, null);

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

        var request = new MediaSearchRequestDto(null, null, null, null, null, null, null, null, null, null, null, null, SortDirection.DESC, null, 2, null, null, null, null);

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

        var firstPageRequest = new MediaSearchRequestDto(null, null, null, null, null, null, null, null, null, null, null, null, SortDirection.DESC, null, 2, null, null, null, null);
        var firstPage = mediaService.search(firstPageRequest);
        assertNotNull(firstPage.cursor());

        var secondPageRequest = new MediaSearchRequestDto(null, null, null, null, null, null, null, null, null, null, null, null, SortDirection.DESC, firstPage.cursor(), 2, null, null, null, null);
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

        var request = new MediaSearchRequestDto(null, null, null, null, null, null, null, null, null, null, null, null, SortDirection.DESC, null, null, null, null, null, null);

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
        var request = new MediaSearchRequestDto(tagFilters, null, null, null, null, null, null, null, null, null, null, null, SortDirection.DESC, null, null, null, null, null, null);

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

        var tagFilters = List.of(new MediaSearchRequestDto.TagFilterDto(personTagId, List.of("Marco")), new MediaSearchRequestDto.TagFilterDto(locationTagId, List.of("Roma")));
        var request = new MediaSearchRequestDto(tagFilters, null, null, null, null, null, null, null, null, null, null, null, SortDirection.DESC, null, null, null, null, null, null);

        var result = mediaService.search(request);

        assertEquals(1, result.items().size());
        assertEquals(mediaMatchingBoth, result.items().getFirst().mediaId());
    }

    @Test
    void search_mediaWithTags_returnsCompactTagValues() {
        var mediaId = insertMedia(Kind.IMAGE, "a.jpg", Instant.parse("2024-01-01T00:00:00Z"));
        var albumTagId = insertTag(TagSourceType.FOLDER_PATH, "Etichetta", "Album");
        var makeTagId = insertTag(TagSourceType.FILE_METADATA, "EXIF", "make");
        insertMediaTagValue(mediaId, albumTagId, MediaTagValueType.AUTOMATIC, "Valmalenco");
        insertMediaTagValue(mediaId, albumTagId, MediaTagValueType.AUTOMATIC, "Vacanze 2025");
        insertMediaTagValue(mediaId, makeTagId, MediaTagValueType.AUTOMATIC, "Apple");

        var request = new MediaSearchRequestDto(null, null, null, null, null, null, null, null, null, null, null, null, SortDirection.DESC, null, null, null, null, null, null);
        var tags = mediaService.search(request).items().getFirst().tags();

        assertEquals(3, tags.size());
        assertTrue(tags.contains(new MediaTagValueDto(albumTagId, "Valmalenco")));
        assertTrue(tags.contains(new MediaTagValueDto(albumTagId, "Vacanze 2025")));
        assertTrue(tags.contains(new MediaTagValueDto(makeTagId, "Apple")));
    }

    @Test
    void search_mediaWithoutTags_returnsEmptyTagList() {
        insertMedia(Kind.IMAGE, "a.jpg", Instant.parse("2024-01-01T00:00:00Z"));

        var request = new MediaSearchRequestDto(null, null, null, null, null, null, null, null, null, null, null, null, SortDirection.DESC, null, null, null, null, null, null);
        var tags = mediaService.search(request).items().getFirst().tags();

        assertNotNull(tags);
        assertTrue(tags.isEmpty());
    }

    @Test
    void search_tagFilterWithoutValues_throwsBadRequest() {
        var personTagId = insertTag(TagSourceType.USER, "Persona", "Persona");
        var tagFilters = List.of(new MediaSearchRequestDto.TagFilterDto(personTagId, List.of()));
        var request = new MediaSearchRequestDto(tagFilters, null, null, null, null, null, null, null, null, null, null, null, SortDirection.DESC, null, null, null, null, null, null);

        assertThrows(BadRequestException.class, () -> mediaService.search(request));
    }

    @Test
    void search_sortAsc_returnsOldestFirstAndCursorContinues() {
        var oldest = insertMedia(Kind.IMAGE, "a.jpg", Instant.parse("2024-01-01T00:00:00Z"));
        var middle = insertMedia(Kind.IMAGE, "b.jpg", Instant.parse("2024-01-02T00:00:00Z"));
        var newest = insertMedia(Kind.IMAGE, "c.jpg", Instant.parse("2024-01-03T00:00:00Z"));

        var firstPage = mediaService.search(new MediaSearchRequestDto(null, null, null, null, null, null, null, null, null, null, null, null, SortDirection.ASC, null, 2, null, null, null, null));
        assertEquals(List.of(oldest, middle), firstPage.items().stream().map(MediaSummaryDto::mediaId).toList());
        assertNotNull(firstPage.cursor());

        var secondPage = mediaService.search(new MediaSearchRequestDto(null, null, null, null, null, null, null, null, null, null, null, null, SortDirection.ASC, firstPage.cursor(), 2, null, null, null, null));
        assertEquals(List.of(newest), secondPage.items().stream().map(MediaSummaryDto::mediaId).toList());
        assertNull(secondPage.cursor());
    }

    @Test
    void search_takenRange_includesBothBoundsAndExcludesOutside() {
        insertMedia(Kind.IMAGE, "before.jpg", Instant.parse("2024-01-14T22:59:59.999Z"));
        var first = insertMedia(Kind.IMAGE, "first.jpg", Instant.parse("2024-01-14T23:00:00Z"));
        var last = insertMedia(Kind.IMAGE, "last.jpg", Instant.parse("2024-01-15T22:59:59.999Z"));
        insertMedia(Kind.IMAGE, "after.jpg", Instant.parse("2024-01-15T23:00:00Z"));

        var result = mediaService.search(new MediaSearchRequestDto(null, null,
                Instant.parse("2024-01-14T23:00:00Z"), Instant.parse("2024-01-15T22:59:59.999Z"),
                null, null, null, null, null, null, null, null, SortDirection.ASC, null, 10, null, null, null, null));

        assertEquals(List.of(first, last), result.items().stream().map(MediaSummaryDto::mediaId).toList());
    }

    @Test
    void search_onlyTakenAfter_hasNoUpperBound() {
        insertMedia(Kind.IMAGE, "before.jpg", Instant.parse("2024-01-01T00:00:00Z"));
        var after = insertMedia(Kind.IMAGE, "after.jpg", Instant.parse("2030-01-01T00:00:00Z"));

        var result = mediaService.search(new MediaSearchRequestDto(null, null,
                Instant.parse("2025-01-01T00:00:00Z"), null,
                null, null, null, null, null, null, null, null, SortDirection.ASC, null, 10, null, null, null, null));

        assertEquals(List.of(after), result.items().stream().map(MediaSummaryDto::mediaId).toList());
    }

    @Test
    void search_sameTakenAt_cursorUsesMediaIdAsTieBreaker() {
        var takenAt = Instant.parse("2024-01-01T00:00:00Z");
        var ids = new ArrayList<UUID>();
        for (int i = 0; i < 3; i++) {
            ids.add(insertMedia(Kind.IMAGE, i + ".jpg", takenAt));
        }

        var firstPage = mediaService.search(new MediaSearchRequestDto(null, null, null, null, null, null, null, null, null, null, null, null, SortDirection.DESC, null, 2, null, null, null, null));
        var secondPage = mediaService.search(new MediaSearchRequestDto(null, null, null, null, null, null, null, null, null, null, null, null, SortDirection.DESC, firstPage.cursor(), 2, null, null, null, null));

        var returned = new ArrayList<UUID>();
        firstPage.items().forEach(i -> returned.add(i.mediaId()));
        secondPage.items().forEach(i -> returned.add(i.mediaId()));
        // Postgres confronta gli UUID byte per byte senza segno: come la stringa esadecimale, non come UUID.compareTo
        var expected = ids.stream().sorted(java.util.Comparator.comparing(UUID::toString).reversed()).toList();
        assertEquals(expected, returned);
    }

    @Test
    void search_takenRange_returnsOnlyMediaInRange() {
        insertMedia(Kind.IMAGE, "before.jpg", Instant.parse("2024-01-01T00:00:00Z"));
        var inRange = insertMedia(Kind.IMAGE, "in.jpg", Instant.parse("2024-02-01T00:00:00Z"));
        insertMedia(Kind.IMAGE, "after.jpg", Instant.parse("2024-03-01T00:00:00Z"));

        var request = new MediaSearchRequestDto(null, null, Instant.parse("2024-01-15T00:00:00Z"), Instant.parse("2024-02-15T00:00:00Z"), null, null, null, null, null, null, null, null, SortDirection.DESC, null, null, null, null, null, null);

        var result = mediaService.search(request);

        assertEquals(List.of(inRange), result.items().stream().map(MediaSummaryDto::mediaId).toList());
    }

    @Test
    void search_dimensionAndGpsFilters_includeBoundsAndExcludeOutside() {
        // MediaUtil inserisce media 30x40 a lat 10, lon 15
        var mediaId = insertMedia(Kind.IMAGE, "a.jpg", Instant.parse("2024-01-01T00:00:00Z"));

        var matching = new MediaSearchRequestDto(null, null, null, null, 30, 30, 40, 40, 10.0, 10.0, 15.0, 15.0, SortDirection.DESC, null, null, null, null, null, null);
        assertEquals(List.of(mediaId), mediaService.search(matching).items().stream().map(MediaSummaryDto::mediaId).toList());

        assertTrue(mediaService.search(new MediaSearchRequestDto(null, null, null, null, 31, null, null, null, null, null, null, null, SortDirection.DESC, null, null, null, null, null, null)).items().isEmpty());
        assertTrue(mediaService.search(new MediaSearchRequestDto(null, null, null, null, null, 29, null, null, null, null, null, null, SortDirection.DESC, null, null, null, null, null, null)).items().isEmpty());
        assertTrue(mediaService.search(new MediaSearchRequestDto(null, null, null, null, null, null, 41, null, null, null, null, null, SortDirection.DESC, null, null, null, null, null, null)).items().isEmpty());
        assertTrue(mediaService.search(new MediaSearchRequestDto(null, null, null, null, null, null, null, 39, null, null, null, null, SortDirection.DESC, null, null, null, null, null, null)).items().isEmpty());
        assertTrue(mediaService.search(new MediaSearchRequestDto(null, null, null, null, null, null, null, null, 10.5, null, null, null, SortDirection.DESC, null, null, null, null, null, null)).items().isEmpty());
        assertTrue(mediaService.search(new MediaSearchRequestDto(null, null, null, null, null, null, null, null, null, 9.5, null, null, SortDirection.DESC, null, null, null, null, null, null)).items().isEmpty());
        assertTrue(mediaService.search(new MediaSearchRequestDto(null, null, null, null, null, null, null, null, null, null, 15.5, null, SortDirection.DESC, null, null, null, null, null, null)).items().isEmpty());
        assertTrue(mediaService.search(new MediaSearchRequestDto(null, null, null, null, null, null, null, null, null, null, null, 14.5, SortDirection.DESC, null, null, null, null, null, null)).items().isEmpty());
    }

    @Test
    void search_tagFilterWithMultipleValues_matchesAnyValue() {
        var albumTagId = insertTag(TagSourceType.FOLDER_PATH, "Etichetta", "Album");
        var valmalenco = insertMedia(Kind.IMAGE, "a.jpg", Instant.parse("2024-01-01T00:00:00Z"));
        var roma = insertMedia(Kind.IMAGE, "b.jpg", Instant.parse("2024-01-02T00:00:00Z"));
        var other = insertMedia(Kind.IMAGE, "c.jpg", Instant.parse("2024-01-03T00:00:00Z"));
        insertMediaTagValue(valmalenco, albumTagId, MediaTagValueType.AUTOMATIC, "Valmalenco");
        insertMediaTagValue(roma, albumTagId, MediaTagValueType.AUTOMATIC, "Roma");
        insertMediaTagValue(other, albumTagId, MediaTagValueType.AUTOMATIC, "Altro");

        var tagFilters = List.of(new MediaSearchRequestDto.TagFilterDto(albumTagId, List.of("Valmalenco", "Roma")));
        var request = new MediaSearchRequestDto(tagFilters, null, null, null, null, null, null, null, null, null, null, null, SortDirection.DESC, null, null, null, null, null, null);

        var result = mediaService.search(request);

        assertEquals(List.of(roma, valmalenco), result.items().stream().map(MediaSummaryDto::mediaId).toList());
    }

    @Test
    void search_mediaAndAssetFields_areMapped() {
        var takenAt = Instant.parse("2024-05-06T07:08:09.123Z");
        var mediaId = insertMedia(Kind.VIDEO, "clip.mp4", takenAt);
        insertAsset(mediaId, MediaAssetType.PREVIEW, Kind.VIDEO, "preview/clip.mp4");

        var item = mediaService.search(new MediaSearchRequestDto(null, null, null, null, null, null, null, null, null, null, null, null, SortDirection.DESC, null, null, null, null, null, null)).items().getFirst();

        assertEquals(mediaId, item.mediaId());
        assertEquals("clip.mp4", item.filename());
        assertEquals(Kind.VIDEO, item.kind());
        assertEquals(10.0, item.gpsLatitude());
        assertEquals(15.0, item.gpsLongitude());
        assertEquals(20.0, item.gpsAltitude());
        assertEquals(takenAt, item.takenAt());
        assertEquals(30, item.width());
        assertEquals(40, item.height());
        assertEquals(1_000L, item.sizeBytes());
        assertEquals(50, item.durationMilliseconds());
        assertEquals("video/mp4", item.contentType());

        var asset = item.assets().getFirst();
        assertEquals(mediaId, asset.mediaId());
        assertNotNull(asset.mediaAssetId());
        assertEquals(MediaAssetType.PREVIEW, asset.mediaAssetType());
        assertEquals(Kind.VIDEO, asset.assetKind());
        assertEquals(10, asset.width());
        assertEquals(20, asset.height());
        assertEquals(500L, asset.sizeBytes());
        assertEquals("image/jpeg", asset.contentType());
        assertEquals("preview/clip.mp4", asset.storagePath());
        assertTrue(asset.url().contains("preview/clip.mp4"));
    }

    @Test
    void search_takenMonthAndDay_returnsMediaOfThatDayInEveryYearInRomeTime() {
        var sameDay = insertMedia(Kind.IMAGE, "a.jpg", Instant.parse("2023-12-13T10:00:00Z"));
        // 12/12 23:30 UTC = 13/12 00:30 a Roma: e' il 13
        var lateNightUtc = insertMedia(Kind.IMAGE, "b.jpg", Instant.parse("2021-12-12T23:30:00Z"));
        // 13/12 23:30 UTC = 14/12 00:30 a Roma: e' il 14
        insertMedia(Kind.IMAGE, "c.jpg", Instant.parse("2020-12-13T23:30:00Z"));
        insertMedia(Kind.IMAGE, "d.jpg", Instant.parse("2022-11-13T10:00:00Z"));

        var request = new MediaSearchRequestDto(null, null, null, null, null, null, null, null, null, null, null, null, SortDirection.DESC, null, null, 12, 13, null, null);

        var result = mediaService.search(request);

        assertEquals(List.of(sameDay, lateNightUtc), result.items().stream().map(MediaSummaryDto::mediaId).toList());
    }

    @Test
    void search_takenMonthWithoutDay_throwsBadRequest() {
        var request = new MediaSearchRequestDto(null, null, null, null, null, null, null, null, null, null, null, null, SortDirection.DESC, null, null, 12, null, null, null);

        assertThrows(BadRequestException.class, () -> mediaService.search(request));
    }

    @Test
    void search_invalidTakenMonthOrDay_throwsBadRequest() {
        var badMonth = new MediaSearchRequestDto(null, null, null, null, null, null, null, null, null, null, null, null, SortDirection.DESC, null, null, 13, 1, null, null);
        var badDay = new MediaSearchRequestDto(null, null, null, null, null, null, null, null, null, null, null, null, SortDirection.DESC, null, null, 1, 32, null, null);

        assertThrows(BadRequestException.class, () -> mediaService.search(badMonth));
        assertThrows(BadRequestException.class, () -> mediaService.search(badDay));
    }

    private UUID insertMedia(Kind kind, String filename, Instant takenAt) {
        var mediaId = mediaUtil.insertMedia(kind, filename, takenAt);
        insertedMediaIds.add(mediaId);
        return mediaId;
    }

    private void insertAsset(UUID mediaId, MediaAssetType mediaAssetType, Kind assetKind, String storagePath) {
        mediaUtil.insertAsset(mediaId, mediaAssetType, assetKind, storagePath);
    }

    private UUID insertTag(TagSourceType source, String namespace, String name) {
        var tagId = mediaUtil.insertTag(source, namespace, name);
        insertedTagIds.add(tagId);
        return tagId;
    }

    private void insertMediaTagValue(UUID mediaId, UUID tagId, MediaTagValueType entrySource, String value) {
        mediaUtil.insertMediaTagValue(mediaId, tagId, entrySource, value);
    }
}