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
import it.vitalegi.pathfinder.repository.MediaRepository;
import it.vitalegi.pathfinder.repository.MediaTagValueRepository;
import it.vitalegi.pathfinder.repository.PurgedMediaRepository;
import it.vitalegi.pathfinder.repository.TagRepository;
import it.vitalegi.pathfinder.util.MediaUtil;
import jakarta.inject.Inject;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@QuarkusTest
class MediaIngestionServiceTest {

    @Inject
    MediaIngestionService mediaIngestionService;
    @Inject
    MediaRepository mediaRepository;
    @Inject
    MediaTagValueRepository mediaTagValueRepository;
    @Inject
    TagRepository tagRepository;
    @Inject
    MediaUtil mediaUtil;
    @Inject
    MediaTrashService mediaTrashService;
    @Inject
    PurgedMediaRepository purgedMediaRepository;
    @ConfigProperty(name = "media.local.dir")
    Path mediaDir;

    @AfterEach
    void cleanup() {
        mediaUtil.cleanup();
        purgedMediaRepository.deleteAll();
    }

    @Test
    void ingest_existingMedia_replacesAutomaticTagsAndKeepsUserTags() {
        var sha256 = UUID.randomUUID().toString().replace("-", "");
        mediaIngestionService.ingest(manifest(sha256, List.of(album("Valmalenco"), exif("make", "Apple"))));
        var mediaId = mediaRepository.findBySha256(sha256).orElseThrow().mediaId();

        var personTagId = mediaUtil.insertTag(TagSourceType.USER, "Persone", "Persona");
        mediaUtil.insertMediaTagValue(mediaId, personTagId, MediaTagValueType.USER_INPUT, "Marco");

        mediaIngestionService.ingest(manifest(sha256, List.of(album("Vacanze 2025"), exif("make", "Apple"))));

        assertEquals(Set.of( //
                "AUTOMATIC Album=Vacanze 2025", //
                "AUTOMATIC make=Apple", //
                "USER_INPUT Persona=Marco"), tagsOf(mediaId));
    }

    @Test
    void ingest_automaticTagEqualToUserTag_keepsSingleUserValue() {
        var sha256 = UUID.randomUUID().toString().replace("-", "");
        mediaIngestionService.ingest(manifest(sha256, List.of()));
        var mediaId = mediaRepository.findBySha256(sha256).orElseThrow().mediaId();

        var albumTagId = tagRepository.findOrInsertTag(TagSourceType.FOLDER_PATH, "Etichetta", "Album");
        mediaUtil.insertMediaTagValue(mediaId, albumTagId, MediaTagValueType.USER_INPUT, "Valmalenco");

        mediaIngestionService.ingest(manifest(sha256, List.of(album("Valmalenco"))));

        assertEquals(Set.of("USER_INPUT Album=Valmalenco"), tagsOf(mediaId));
    }

    @Test
    void ingest_mediaInTheTrash_staysInTheTrash() {
        var sha256 = UUID.randomUUID().toString().replace("-", "");
        mediaIngestionService.ingest(manifest(sha256, List.of()));
        var mediaId = mediaRepository.findBySha256(sha256).orElseThrow().mediaId();
        mediaTrashService.delete(List.of(mediaId));

        mediaIngestionService.ingest(manifest(sha256, List.of(album("Valmalenco"))));

        assertNotNull(mediaRepository.findBySha256(sha256).orElseThrow().deletedAt());
    }

    @Test
    void ingest_purgedContent_isIgnoredAndTheFilesJustUploadedAreRemoved() throws IOException {
        var sha256 = UUID.randomUUID().toString().replace("-", "");
        mediaIngestionService.ingest(manifest(sha256, List.of()));
        var mediaId = mediaRepository.findBySha256(sha256).orElseThrow().mediaId();
        mediaTrashService.delete(List.of(mediaId));
        mediaTrashService.purge(List.of(mediaId));
        var uploaded = mediaDir.resolve("v4/preview/" + sha256 + ".jpg");
        Files.createDirectories(uploaded.getParent());
        Files.writeString(uploaded, "jpg");

        mediaIngestionService.ingest(manifest(sha256, List.of()));

        assertTrue(mediaRepository.findBySha256(sha256).isEmpty());
        assertFalse(Files.exists(uploaded));
    }

    @Test
    void ingest_positionZeroZero_isSavedAsNoPosition() {
        // Alcune fotocamere (es. Pixel) scrivono GPS 0/0 quando non hanno il segnale: non è una posizione vera
        var sha256 = UUID.randomUUID().toString().replace("-", "");

        mediaIngestionService.ingest(manifest(sha256, List.of(), 0.0, 0.0, 12.0));

        var media = mediaRepository.findBySha256(sha256).orElseThrow();
        assertNull(media.gpsLatitude());
        assertNull(media.gpsLongitude());
        assertNull(media.gpsAltitude());
    }

    @Test
    void ingest_positionOnTheEquatorOnly_isKept() {
        var sha256 = UUID.randomUUID().toString().replace("-", "");

        mediaIngestionService.ingest(manifest(sha256, List.of(), 0.0, 32.5, null));

        var media = mediaRepository.findBySha256(sha256).orElseThrow();
        assertEquals(0.0, media.gpsLatitude());
        assertEquals(32.5, media.gpsLongitude());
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

    private static MediaIngestionDto manifest(String sha256, List<MediaTagIngestionDto> tags) {
        return manifest(sha256, tags, 46.0, 9.0, 1500.0);
    }

    private static MediaIngestionDto manifest(String sha256, List<MediaTagIngestionDto> tags, Double latitude, Double longitude,
                                              Double altitude) {
        var asset = new MediaAssetIngestionDto(MediaAssetType.PREVIEW, Kind.IMAGE, 900, 1200, 1000L, "image/jpeg", "v4/preview/" + sha256 + ".jpg");
        return new MediaIngestionDto("Valmalenco/IMG_1.jpeg", Kind.IMAGE, Instant.parse("2025-07-12T16:42:00Z"), //
                latitude, longitude, altitude, "image/jpeg", 1932, 2576, 2_400_000L, null, "IMG_1.jpeg", sha256, 4, //
                List.of(asset), tags);
    }
}
