package it.vitalegi.pathfinder.repository;

import io.quarkus.test.junit.QuarkusTest;
import it.vitalegi.pathfinder.constant.Kind;
import it.vitalegi.pathfinder.constant.MediaAssetType;
import it.vitalegi.pathfinder.constant.MediaTagValueType;
import it.vitalegi.pathfinder.constant.TagSourceType;
import it.vitalegi.pathfinder.dto.AddMediaAssetDto;
import it.vitalegi.pathfinder.dto.AddMediaDto;
import it.vitalegi.pathfinder.dto.MediaAssetDto;
import it.vitalegi.pathfinder.dto.MediaDto;
import it.vitalegi.pathfinder.dto.MediaTagDto;
import it.vitalegi.pathfinder.dto.MediaTagValueDto;
import it.vitalegi.pathfinder.util.MediaUtil;
import jakarta.inject.Inject;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Verifica la mappatura tra tabelle e DTO delle query dei repository. */
@QuarkusTest
class RepositoryTest {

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

    @BeforeEach
    @AfterEach
    void cleanup() {
        mediaUtil.cleanup();
    }

    @Test
    void findBySha256_existingMedia_returnsAllFields() {
        var takenAt = Instant.parse("2024-05-06T07:08:09.123Z");
        var media = new AddMediaDto(UUID.randomUUID(), "a.jpg", Kind.IMAGE, 1.5, 2.5, 3.5, takenAt, 100, 200, 300L, null, "image/jpeg", "sha-a", 4);
        mediaRepository.insert(media);

        var found = mediaRepository.findBySha256("sha-a").orElseThrow();

        assertEquals(media.mediaId(), found.mediaId());
        assertEquals("a.jpg", found.filename());
        assertEquals(Kind.IMAGE, found.kind());
        assertEquals(1.5, found.gpsLatitude());
        assertEquals(2.5, found.gpsLongitude());
        assertEquals(3.5, found.gpsAltitude());
        assertEquals(takenAt, found.takenAt());
        assertEquals(100, found.width());
        assertEquals(200, found.height());
        assertEquals(300L, found.sizeBytes());
        assertEquals(null, found.durationMilliseconds());
        assertEquals("image/jpeg", found.contentType());
        assertEquals("sha-a", found.sha256());
        assertEquals(4, found.pipelineVersion());
    }

    @Test
    void findBySha256_unknownHash_returnsEmpty() {
        assertTrue(mediaRepository.findBySha256("missing").isEmpty());
    }

    @Test
    void update_existingMedia_changesFields() {
        var mediaId = UUID.randomUUID();
        mediaRepository.insert(new AddMediaDto(mediaId, "a.jpg", Kind.IMAGE, null, null, null, Instant.parse("2024-01-01T00:00:00Z"), 1, 2, 3L, null, "image/jpeg", "sha-a", 1));

        mediaRepository.update(mediaId, new AddMediaDto(mediaId, "b.mp4", Kind.VIDEO, 4.0, 5.0, 6.0, Instant.parse("2024-02-01T00:00:00Z"), 7, 8, 9L, 10, "video/mp4", "sha-b", 2));

        var found = mediaRepository.findBySha256("sha-b").orElseThrow();
        assertEquals(mediaId, found.mediaId());
        assertEquals("b.mp4", found.filename());
        assertEquals(Kind.VIDEO, found.kind());
        assertEquals(Instant.parse("2024-02-01T00:00:00Z"), found.takenAt());
        assertEquals(10, found.durationMilliseconds());
        assertEquals(2, found.pipelineVersion());
    }

    @Test
    void findByMediaIds_returnsOnlyRequestedMedia() {
        var a = mediaUtil.insertMedia(Kind.IMAGE, "a.jpg", Instant.parse("2024-01-01T00:00:00Z"));
        var b = mediaUtil.insertMedia(Kind.VIDEO, "b.mp4", Instant.parse("2024-01-02T00:00:00Z"));
        mediaUtil.insertMedia(Kind.IMAGE, "c.jpg", Instant.parse("2024-01-03T00:00:00Z"));

        var found = mediaRepository.findByMediaIds(List.of(a, b));

        assertEquals(2, found.size());
        var video = found.stream().filter(m -> m.mediaId().equals(b)).findFirst().orElseThrow();
        assertEquals(new MediaDto(b, "b.mp4", Kind.VIDEO, 10.0, 15.0, 20.0, Instant.parse("2024-01-02T00:00:00Z"), 30, 40, 1_000L, 50, "video/mp4"), video);
    }

    @Test
    void findByMediaIds_mediaInTheTrash_isNotDownloadable() {
        var kept = mediaUtil.insertMedia();
        var deleted = mediaUtil.insertMedia();
        mediaRepository.softDelete(List.of(deleted), Instant.parse("2026-12-01T00:00:00Z"));

        var found = mediaRepository.findByMediaIds(List.of(kept, deleted));

        assertEquals(List.of(kept), found.stream().map(MediaDto::mediaId).toList());
    }

    @Test
    void findByMediaIdsAndType_returnsOnlyAssetsOfThatType() {
        var mediaId = mediaUtil.insertMedia();
        var original = new AddMediaAssetDto(UUID.randomUUID(), mediaId, MediaAssetType.ORIGINAL, Kind.IMAGE, 1, 2, 3L, "image/jpeg", "original/a.jpg");
        mediaAssetRepository.insert(original);
        mediaUtil.insertAsset(mediaId, MediaAssetType.PREVIEW, Kind.IMAGE, "preview/a.jpg");

        var found = mediaAssetRepository.findByMediaIdsAndType(List.of(mediaId), MediaAssetType.ORIGINAL);

        assertEquals(List.of(new MediaAssetDto(mediaId, original.mediaAssetId(), MediaAssetType.ORIGINAL, Kind.IMAGE, 1, 2, 3L, "image/jpeg", "original/a.jpg", null)), found);
    }

    @Test
    void updateAndDeleteAsset_changeOnlyThatAsset() {
        var mediaId = mediaUtil.insertMedia();
        var assetId = UUID.randomUUID();
        mediaAssetRepository.insert(new AddMediaAssetDto(assetId, mediaId, MediaAssetType.ORIGINAL, Kind.IMAGE, 1, 2, 3L, "image/jpeg", "old.jpg"));

        mediaAssetRepository.update(assetId, new AddMediaAssetDto(null, null, MediaAssetType.ORIGINAL, Kind.VIDEO, 4, 5, 6L, "video/mp4", "new.mp4"));
        var updated = mediaAssetRepository.findByMediaIdsAndType(List.of(mediaId), MediaAssetType.ORIGINAL);
        assertEquals(List.of(new MediaAssetDto(mediaId, assetId, MediaAssetType.ORIGINAL, Kind.VIDEO, 4, 5, 6L, "video/mp4", "new.mp4", null)), updated);

        mediaAssetRepository.deleteById(assetId);
        assertTrue(mediaAssetRepository.findByMediaIdsAndType(List.of(mediaId), MediaAssetType.ORIGINAL).isEmpty());
    }

    @Test
    void findOrInsertTag_sameKey_returnsSameId() {
        var first = tagRepository.findOrInsertTag(TagSourceType.USER, "ns", "name");
        var second = tagRepository.findOrInsertTag(TagSourceType.USER, "ns", "name");
        var otherSource = tagRepository.findOrInsertTag(TagSourceType.FOLDER_PATH, "ns", "name");

        assertEquals(first, second);
        assertEquals(Optional.of(first), tagRepository.findId(TagSourceType.USER, "ns", "name"));
        assertTrue(!first.equals(otherSource));
    }

    @Test
    void findAllTagValues_returnsDistinctSortedValuesWithoutExif() {
        var m1 = mediaUtil.insertMedia();
        var m2 = mediaUtil.insertMedia();
        var album = mediaUtil.insertTag(TagSourceType.FOLDER_PATH, "Etichetta", "Album");
        var person = mediaUtil.insertTag(TagSourceType.USER, "Persone", "Persona");
        var exif = mediaUtil.insertTag(TagSourceType.FILE_METADATA, "EXIF", "Make");
        mediaUtil.insertMediaTagValue(m1, album, MediaTagValueType.AUTOMATIC, "Roma");
        mediaUtil.insertMediaTagValue(m2, album, MediaTagValueType.AUTOMATIC, "Roma");
        mediaUtil.insertMediaTagValue(m2, album, MediaTagValueType.AUTOMATIC, "Milano");
        mediaUtil.insertMediaTagValue(m1, person, MediaTagValueType.USER_INPUT, "Marco");
        mediaUtil.insertMediaTagValue(m1, exif, MediaTagValueType.AUTOMATIC, "Apple");

        var rows = tagRepository.findAllTagValues();

        assertEquals(List.of( //
                new TagValueRow("Etichetta", album, "Album", TagSourceType.FOLDER_PATH, "Milano"), //
                new TagValueRow("Etichetta", album, "Album", TagSourceType.FOLDER_PATH, "Roma"), //
                new TagValueRow("Persone", person, "Persona", TagSourceType.USER, "Marco")), rows);
    }

    @Test
    void mediaTagValueQueries_returnTagsOfRequestedMedia() {
        var m1 = mediaUtil.insertMedia();
        var m2 = mediaUtil.insertMedia();
        var album = mediaUtil.insertTag(TagSourceType.FOLDER_PATH, "Etichetta", "Album");
        var person = mediaUtil.insertTag(TagSourceType.USER, "Persone", "Persona");
        mediaUtil.insertMediaTagValue(m1, album, MediaTagValueType.AUTOMATIC, "Roma");
        mediaUtil.insertMediaTagValue(m1, person, MediaTagValueType.USER_INPUT, "Marco");
        mediaUtil.insertMediaTagValue(m2, album, MediaTagValueType.AUTOMATIC, "Milano");

        var tags = mediaTagValueRepository.findByMediaIds(List.of(m1));
        assertEquals(2, tags.size());
        var personTag = tags.stream().filter(t -> t.tagId().equals(person)).findFirst().orElseThrow();
        assertEquals(new MediaTagDto(personTag.mediaTagId(), m1, MediaTagValueType.USER_INPUT, person, "Persone", "Persona", "Marco"), personTag);

        var values = mediaTagValueRepository.findValuesByMediaIds(List.of(m1, m2));
        assertEquals(List.of(new MediaTagValueDto(album, "Milano")), values.get(m2));
        assertEquals(2, values.get(m1).size());
        assertTrue(values.get(m1).contains(new MediaTagValueDto(person, "Marco")));
        assertTrue(mediaTagValueRepository.findValuesByMediaIds(List.of()).isEmpty());

        assertEquals(Optional.of(personTag.mediaTagId()), mediaTagValueRepository.findMediaTagValueByMediaAndTag(m1, person));
        assertTrue(mediaTagValueRepository.findMediaTagValueByMediaAndTag(m2, person).isEmpty());
    }

    @Test
    void deleteByMediaIdAndEntrySource_keepsOtherSources() {
        var m1 = mediaUtil.insertMedia();
        var album = mediaUtil.insertTag(TagSourceType.FOLDER_PATH, "Etichetta", "Album");
        var person = mediaUtil.insertTag(TagSourceType.USER, "Persone", "Persona");
        mediaUtil.insertMediaTagValue(m1, album, MediaTagValueType.AUTOMATIC, "Roma");
        mediaUtil.insertMediaTagValue(m1, person, MediaTagValueType.USER_INPUT, "Marco");

        mediaTagValueRepository.deleteByMediaIdAndEntrySource(m1, MediaTagValueType.AUTOMATIC);

        assertEquals(List.of(person), mediaTagValueRepository.findByMediaIds(List.of(m1)).stream().map(MediaTagDto::tagId).toList());
    }
}
