package it.vitalegi.pathfinder.service;

import io.quarkus.test.junit.QuarkusTest;
import it.vitalegi.pathfinder.constant.Kind;
import it.vitalegi.pathfinder.constant.MediaAssetType;
import it.vitalegi.pathfinder.constant.MediaTagValueType;
import it.vitalegi.pathfinder.constant.TagSourceType;
import it.vitalegi.pathfinder.dto.MediaAssetIngestionDto;
import it.vitalegi.pathfinder.dto.MediaIngestionDto;
import it.vitalegi.pathfinder.dto.MediaTagDto;
import it.vitalegi.pathfinder.dto.MediaTagIngestionDto;
import it.vitalegi.pathfinder.dto.UpdateMediaMetadataRequest;
import it.vitalegi.pathfinder.dto.UpdateMediaMetadataRequest.Gps;
import it.vitalegi.pathfinder.dto.UpdateMediaMetadataRequest.TagValue;
import it.vitalegi.pathfinder.repository.MediaRepository;
import it.vitalegi.pathfinder.repository.MediaTagValueRepository;
import it.vitalegi.pathfinder.repository.PurgedMediaRepository;
import it.vitalegi.pathfinder.repository.TagRepository;
import it.vitalegi.pathfinder.util.MediaUtil;
import jakarta.inject.Inject;
import jakarta.ws.rs.BadRequestException;
import jakarta.ws.rs.NotFoundException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@QuarkusTest
class MediaMetadataServiceTest {

    private static final Instant TAKEN_AT = Instant.parse("2025-07-12T16:42:00Z");

    @Inject
    MediaMetadataService mediaMetadataService;
    @Inject
    MediaIngestionService mediaIngestionService;
    @Inject
    MediaTrashService mediaTrashService;
    @Inject
    MediaRepository mediaRepository;
    @Inject
    MediaTagValueRepository mediaTagValueRepository;
    @Inject
    TagRepository tagRepository;
    @Inject
    PurgedMediaRepository purgedMediaRepository;
    @Inject
    MediaUtil mediaUtil;

    String sha256;
    UUID mediaId;
    UUID albumTagId;

    @BeforeEach
    void setUp() {
        sha256 = UUID.randomUUID().toString().replace("-", "");
        mediaIngestionService.ingest(manifest(List.of(album("Valmalenco"), exif("make", "Apple"))));
        mediaId = mediaRepository.findBySha256(sha256).orElseThrow().mediaId();
        albumTagId = tagRepository.findOrInsertTag(TagSourceType.FOLDER_PATH, "Etichetta", "Album");
    }

    @AfterEach
    void cleanup() {
        mediaUtil.cleanup();
        purgedMediaRepository.deleteAll();
    }

    @Test
    void update_takenAtAndPosition_areSavedAndAReingestionKeepsThem() {
        var newTakenAt = Instant.parse("2025-07-13T08:00:00Z");

        var updated = mediaMetadataService.update(mediaId, request(newTakenAt, new Gps(45.5, 9.2, null), currentTags()));
        mediaIngestionService.ingest(manifest(List.of(album("Valmalenco"))));

        assertEquals(newTakenAt, updated.takenAt());
        var media = mediaRepository.findById(mediaId).orElseThrow();
        assertEquals(newTakenAt, media.takenAt());
        assertEquals(45.5, media.gpsLatitude());
        assertEquals(9.2, media.gpsLongitude());
        assertNull(media.gpsAltitude());
    }

    @Test
    void update_withoutChanges_leavesTheFieldsToTheIngestion() {
        mediaMetadataService.update(mediaId, request(TAKEN_AT, new Gps(46.0, 9.0, 1500.0), currentTags()));

        mediaIngestionService.ingest(manifestTakenAt(Instant.parse("2025-07-12T10:00:00Z")));

        assertEquals(Instant.parse("2025-07-12T10:00:00Z"), mediaRepository.findById(mediaId).orElseThrow().takenAt());
    }

    @Test
    void update_withoutPosition_removesItForGood() {
        mediaMetadataService.update(mediaId, request(TAKEN_AT, null, currentTags()));
        mediaIngestionService.ingest(manifest(List.of(album("Valmalenco"))));

        var media = mediaRepository.findById(mediaId).orElseThrow();
        assertNull(media.gpsLatitude());
        assertNull(media.gpsLongitude());
    }

    @Test
    void update_newAlbumOnTheExistingAlbumTag_isAUserValue() {
        var tags = new ArrayList<>(currentTags());
        tags.add(new TagValue(albumTagId, null, null, "Vacanze 2025"));

        var updated = mediaMetadataService.update(mediaId, request(TAKEN_AT, gps(), tags));

        assertTrue(tagsOf(mediaId).contains("USER_INPUT Album=Vacanze 2025"));
        assertTrue(updated.tags().stream().anyMatch(t -> t.tagId().equals(albumTagId) && t.value().equals("Vacanze 2025")));
    }

    @Test
    void update_newTag_isCreatedAsAUserTag() {
        var tags = new ArrayList<>(currentTags());
        tags.add(new TagValue(null, "Persone", "Persona", " Marco "));

        mediaMetadataService.update(mediaId, request(TAKEN_AT, gps(), tags));

        var tagId = tagRepository.findOrInsertTag(TagSourceType.USER, "Persone", "Persona");
        assertTrue(mediaTagValueRepository.findByMediaIds(List.of(mediaId)).stream() //
                .anyMatch(t -> t.tagId().equals(tagId) && t.value().equals("Marco")));
    }

    @Test
    void update_removedAutomaticAlbum_doesNotComeBackWithTheIngestion() {
        mediaMetadataService.update(mediaId, request(TAKEN_AT, gps(), List.of()));

        mediaIngestionService.ingest(manifest(List.of(album("Valmalenco"), album("Lago"), exif("make", "Apple"))));

        assertEquals(Set.of("AUTOMATIC Album=Lago", "AUTOMATIC make=Apple"), tagsOf(mediaId));
    }

    @Test
    void update_removedValueAddedAgain_isKept() {
        mediaMetadataService.update(mediaId, request(TAKEN_AT, gps(), List.of()));

        mediaMetadataService.update(mediaId, request(TAKEN_AT, gps(), List.of(new TagValue(albumTagId, null, null, "Valmalenco"))));
        mediaIngestionService.ingest(manifest(List.of(album("Valmalenco"))));

        assertTrue(tagsOf(mediaId).stream().anyMatch(t -> t.endsWith("Album=Valmalenco")));
    }

    @Test
    void update_neverTouchesTheExifTags() {
        mediaMetadataService.update(mediaId, request(TAKEN_AT, gps(), List.of()));

        assertEquals(Set.of("AUTOMATIC make=Apple"), tagsOf(mediaId));
    }

    @Test
    void update_mediaInTheTrash_isNotFound() {
        mediaTrashService.delete(List.of(mediaId));

        assertThrows(NotFoundException.class, () -> mediaMetadataService.update(mediaId, request(TAKEN_AT, gps(), currentTags())));
    }

    @Test
    void update_unknownMedia_isNotFound() {
        assertThrows(NotFoundException.class, () -> mediaMetadataService.update(UUID.randomUUID(), request(TAKEN_AT, gps(), List.of())));
    }

    @Test
    void update_invalidValues_areRejected() {
        assertThrows(BadRequestException.class, () -> mediaMetadataService.update(mediaId, request(null, gps(), List.of())));
        assertThrows(BadRequestException.class, () -> mediaMetadataService.update(mediaId, request(TAKEN_AT, new Gps(91.0, 9.0, null), List.of())));
        assertThrows(BadRequestException.class, () -> mediaMetadataService.update(mediaId, request(TAKEN_AT, new Gps(45.0, null, null), List.of())));
        assertThrows(BadRequestException.class, () -> mediaMetadataService.update(mediaId,
                request(TAKEN_AT, gps(), List.of(new TagValue(null, "Persone", "Persona", " ")))));
        assertThrows(BadRequestException.class, () -> mediaMetadataService.update(mediaId,
                request(TAKEN_AT, gps(), List.of(new TagValue(null, "EXIF", "make", "Canon")))));
        assertEquals(TAKEN_AT, mediaRepository.findById(mediaId).orElseThrow().takenAt());
    }

    private List<TagValue> currentTags() {
        return List.of(new TagValue(albumTagId, null, null, "Valmalenco"));
    }

    private static Gps gps() {
        return new Gps(46.0, 9.0, 1500.0);
    }

    private static UpdateMediaMetadataRequest request(Instant takenAt, Gps gps, List<TagValue> tags) {
        return new UpdateMediaMetadataRequest(takenAt, gps, tags);
    }

    private Set<String> tagsOf(UUID mediaId) {
        return mediaTagValueRepository.findByMediaIds(List.of(mediaId)).stream() //
                .map((MediaTagDto t) -> t.entrySource() + " " + t.name() + "=" + t.value()) //
                .collect(Collectors.toSet());
    }

    private static MediaTagIngestionDto album(String value) {
        return new MediaTagIngestionDto("Etichetta", "Album", value, TagSourceType.FOLDER_PATH);
    }

    private static MediaTagIngestionDto exif(String name, String value) {
        return new MediaTagIngestionDto("EXIF", name, value, TagSourceType.FILE_METADATA);
    }

    private MediaIngestionDto manifest(List<MediaTagIngestionDto> tags) {
        return manifest(TAKEN_AT, tags);
    }

    private MediaIngestionDto manifestTakenAt(Instant takenAt) {
        return manifest(takenAt, List.of(album("Valmalenco")));
    }

    private MediaIngestionDto manifest(Instant takenAt, List<MediaTagIngestionDto> tags) {
        var asset = new MediaAssetIngestionDto(MediaAssetType.PREVIEW, Kind.IMAGE, 900, 1200, 1000L, "image/jpeg", "v4/preview/" + sha256 + ".jpg");
        return new MediaIngestionDto("Valmalenco/IMG_1.jpeg", Kind.IMAGE, takenAt, //
                46.0, 9.0, 1500.0, "image/jpeg", 1932, 2576, 2_400_000L, null, "IMG_1.jpeg", sha256, 4, //
                List.of(asset), tags);
    }
}
