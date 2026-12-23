package it.vitalegi.pathfinder.service;

import io.quarkus.test.junit.QuarkusTest;
import it.vitalegi.pathfinder.constant.Kind;
import it.vitalegi.pathfinder.constant.MediaAssetType;
import it.vitalegi.pathfinder.constant.MediaTagValueType;
import it.vitalegi.pathfinder.constant.TagSourceType;
import it.vitalegi.pathfinder.dto.MediaSearchRequestDto;
import it.vitalegi.pathfinder.dto.MediaSummaryDto;
import it.vitalegi.pathfinder.dto.TagDto;
import it.vitalegi.pathfinder.repository.MediaRepository;
import it.vitalegi.pathfinder.repository.PurgedMediaRepository;
import it.vitalegi.pathfinder.util.MediaUtil;
import jakarta.inject.Inject;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@QuarkusTest
class MediaTrashServiceTest {

    @Inject
    MediaTrashService mediaTrashService;
    @Inject
    MediaService mediaService;
    @Inject
    TagService tagService;
    @Inject
    MediaRepository mediaRepository;
    @Inject
    PurgedMediaRepository purgedMediaRepository;
    @Inject
    MediaUtil mediaUtil;
    @ConfigProperty(name = "media.local.dir")
    Path mediaDir;

    @AfterEach
    void cleanup() {
        mediaUtil.cleanup();
        purgedMediaRepository.deleteAll();
    }

    @Test
    void delete_hidesTheMediaFromTheGalleryAndPutsItInTheTrash() {
        var kept = insertMedia("2024-01-01T00:00:00Z");
        var deleted = insertMedia("2024-01-02T00:00:00Z");

        mediaTrashService.delete(List.of(deleted));

        assertEquals(List.of(kept), ids(mediaService.search(searchAll()).items()));
        var trash = mediaTrashService.trash(null, 10).items();
        assertEquals(List.of(deleted), ids(trash));
        assertNotNull(trash.getFirst().deletedAt());
    }

    @Test
    void delete_mediaAlreadyInTheTrash_keepsTheFirstDeletionTime() {
        var mediaId = insertMedia("2024-01-01T00:00:00Z");
        var firstDeletion = Instant.parse("2026-12-01T10:00:00Z");
        mediaRepository.softDelete(List.of(mediaId), firstDeletion);

        mediaTrashService.delete(List.of(mediaId));

        assertEquals(firstDeletion, mediaRepository.findById(mediaId).orElseThrow().deletedAt());
    }

    @Test
    void restore_bringsTheMediaBackToTheGallery() {
        var mediaId = insertMedia("2024-01-01T00:00:00Z");
        mediaTrashService.delete(List.of(mediaId));

        mediaTrashService.restore(List.of(mediaId));

        assertEquals(List.of(mediaId), ids(mediaService.search(searchAll()).items()));
        assertTrue(mediaTrashService.trash(null, 10).items().isEmpty());
        assertNull(mediaRepository.findById(mediaId).orElseThrow().deletedAt());
    }

    @Test
    void trash_listsTheLatestDeletionsFirstWithACursor() {
        var now = Instant.now();
        var oldest = deletedAt(now.minus(Duration.ofDays(3)));
        var middle = deletedAt(now.minus(Duration.ofDays(2)));
        var newest = deletedAt(now.minus(Duration.ofDays(1)));

        var first = mediaTrashService.trash(null, 2);
        var second = mediaTrashService.trash(first.cursor(), 2);

        assertEquals(List.of(newest, middle), ids(first.items()));
        assertEquals(List.of(oldest), ids(second.items()));
        assertNull(second.cursor());
    }

    @Test
    void trash_purgesTheMediaDeletedMoreThan30DaysAgo() {
        var expired = deletedAt(Instant.now().minus(Duration.ofDays(31)));
        var recent = deletedAt(Instant.now().minus(Duration.ofDays(29)));

        var trash = mediaTrashService.trash(null, 10).items();

        assertEquals(List.of(recent), ids(trash));
        assertTrue(mediaRepository.findById(expired).isEmpty());
    }

    @Test
    void purge_removesTheMediaItsFilesAndRemembersItsContent() throws IOException {
        var mediaId = insertMedia("2024-01-01T00:00:00Z");
        var file = givenFile("v4/preview/" + mediaId + ".jpg");
        mediaUtil.insertAsset(mediaId, MediaAssetType.PREVIEW, Kind.IMAGE, "v4/preview/" + mediaId + ".jpg");
        var sha256 = mediaRepository.findById(mediaId).orElseThrow().sha256();
        mediaTrashService.delete(List.of(mediaId));

        mediaTrashService.purge(List.of(mediaId));

        assertTrue(mediaRepository.findById(mediaId).isEmpty());
        assertFalse(Files.exists(file));
        assertTrue(purgedMediaRepository.isPurged(sha256));
    }

    @Test
    void purge_mediaNotInTheTrash_isIgnored() {
        var mediaId = insertMedia("2024-01-01T00:00:00Z");

        mediaTrashService.purge(List.of(mediaId));

        assertTrue(mediaRepository.findById(mediaId).isPresent());
    }

    @Test
    void purge_keepsAFileStillUsedByAnotherMedia() throws IOException {
        var purged = insertMedia("2024-01-01T00:00:00Z");
        var other = insertMedia("2024-01-02T00:00:00Z");
        var file = givenFile("v4/preview/shared.jpg");
        mediaUtil.insertAsset(purged, MediaAssetType.PREVIEW, Kind.IMAGE, "v4/preview/shared.jpg");
        mediaUtil.insertAsset(other, MediaAssetType.PREVIEW, Kind.IMAGE, "v4/preview/shared.jpg");
        mediaTrashService.delete(List.of(purged));

        mediaTrashService.purge(List.of(purged));

        assertTrue(Files.exists(file));
    }

    @Test
    void purgeExpired_removesOnlyTheMediaDeletedMoreThan30DaysBefore() {
        var now = Instant.parse("2026-12-21T12:00:00Z");
        var expired = deletedAt(now.minus(Duration.ofDays(30)).minusSeconds(1));
        var recent = deletedAt(now.minus(Duration.ofDays(30)).plusSeconds(1));

        mediaTrashService.purgeExpired(now);

        assertTrue(mediaRepository.findById(expired).isEmpty());
        assertTrue(mediaRepository.findById(recent).isPresent());
    }

    @Test
    void tags_onlyUsedByDeletedMedia_disappearFromTheFilters() {
        var kept = insertMedia("2024-01-01T00:00:00Z");
        var deleted = insertMedia("2024-01-02T00:00:00Z");
        var album = mediaUtil.insertTag(TagSourceType.FOLDER_PATH, "Etichetta", "Album");
        mediaUtil.insertMediaTagValue(kept, album, MediaTagValueType.AUTOMATIC, "Mare");
        mediaUtil.insertMediaTagValue(deleted, album, MediaTagValueType.AUTOMATIC, "Montagna");

        mediaTrashService.delete(List.of(deleted));

        var values = tagService.getTagFilters().stream().flatMap(ns -> ns.tags().stream()) //
                .flatMap((TagDto t) -> t.values().stream()).toList();
        assertEquals(List.of("Mare"), values);
    }

    private Path givenFile(String storagePath) throws IOException {
        var file = mediaDir.resolve(storagePath);
        Files.createDirectories(file.getParent());
        Files.writeString(file, "jpg");
        return file;
    }

    private UUID deletedAt(Instant deletedAt) {
        var mediaId = insertMedia("2024-01-01T00:00:00Z");
        mediaRepository.softDelete(List.of(mediaId), deletedAt);
        return mediaId;
    }

    private UUID insertMedia(String takenAt) {
        return mediaUtil.insertMedia(Kind.IMAGE, UUID.randomUUID() + ".jpg", Instant.parse(takenAt));
    }

    private static MediaSearchRequestDto searchAll() {
        return new MediaSearchRequestDto(null, null, null, null, null, null, null, null, null, null, null, null, "asc", null, 50, null, null, null, null);
    }

    private static List<UUID> ids(List<MediaSummaryDto> items) {
        return items.stream().map(MediaSummaryDto::mediaId).toList();
    }
}
