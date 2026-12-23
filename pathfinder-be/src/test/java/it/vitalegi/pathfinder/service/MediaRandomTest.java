package it.vitalegi.pathfinder.service;

import io.quarkus.test.junit.QuarkusTest;
import it.vitalegi.pathfinder.constant.Kind;
import it.vitalegi.pathfinder.constant.MediaAssetType;
import it.vitalegi.pathfinder.dto.MediaSummaryDto;
import it.vitalegi.pathfinder.util.MediaUtil;
import jakarta.inject.Inject;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** "Mi sento fortunato" (issue #61): media a caso e media per id. */
@QuarkusTest
class MediaRandomTest {

    static final UUID FIRST = UUID.fromString("10000000-0000-4000-8000-000000000000");
    static final UUID SECOND = UUID.fromString("50000000-0000-4000-8000-000000000000");
    static final UUID THIRD = UUID.fromString("90000000-0000-4000-8000-000000000000");

    @Inject
    MediaService mediaService;
    @Inject
    MediaTrashService mediaTrashService;
    @Inject
    MediaUtil mediaUtil;

    @AfterEach
    void cleanup() {
        mediaUtil.cleanup();
    }

    @Test
    void random_noMedia_returnsNothing() {
        assertEquals(Optional.empty(), mediaService.random(SECOND));
    }

    @Test
    void random_returnsTheFirstMediaFromTheRandomPoint() {
        mediaUtil.insertMedia(FIRST);
        mediaUtil.insertMedia(SECOND);
        mediaUtil.insertMedia(THIRD);

        var pivot = UUID.fromString("40000000-0000-4000-8000-000000000000");

        assertEquals(SECOND, mediaService.random(pivot).orElseThrow().mediaId());
    }

    @Test
    void random_afterTheLastMedia_startsAgainFromTheFirst() {
        mediaUtil.insertMedia(FIRST);
        mediaUtil.insertMedia(SECOND);

        var pivot = UUID.fromString("f0000000-0000-4000-8000-000000000000");

        assertEquals(FIRST, mediaService.random(pivot).orElseThrow().mediaId());
    }

    @Test
    void random_skipsTheMediaInTheTrash() {
        mediaUtil.insertMedia(FIRST);
        mediaUtil.insertMedia(SECOND);
        mediaUtil.insertMedia(THIRD);
        mediaTrashService.delete(List.of(SECOND, THIRD));

        var pivot = UUID.fromString("40000000-0000-4000-8000-000000000000");

        assertEquals(FIRST, mediaService.random(pivot).orElseThrow().mediaId());
    }

    @Test
    void random_onlyMediaInTheTrash_returnsNothing() {
        mediaUtil.insertMedia(FIRST);
        mediaTrashService.delete(List.of(FIRST));

        assertEquals(Optional.empty(), mediaService.random(SECOND));
    }

    @Test
    void random_returnsTheSignedAssets() {
        mediaUtil.insertMedia(FIRST);
        mediaUtil.insertAsset(FIRST, MediaAssetType.PREVIEW, Kind.IMAGE, "/preview/a.jpg");

        MediaSummaryDto media = mediaService.random(SECOND).orElseThrow();

        assertEquals(1, media.assets().size());
        assertTrue(media.assets().getFirst().url().contains("/preview/a.jpg"));
    }

    @Test
    void random_withoutAPoint_returnsOneOfTheMedia() {
        mediaUtil.insertMedia(FIRST);
        mediaUtil.insertMedia(SECOND);

        var mediaId = mediaService.random().orElseThrow().mediaId();

        assertTrue(List.of(FIRST, SECOND).contains(mediaId));
    }

    @Test
    void summary_returnsTheMediaWithItsSignedAssets() {
        mediaUtil.insertMedia(FIRST);
        mediaUtil.insertAsset(FIRST, MediaAssetType.PREVIEW, Kind.IMAGE, "/preview/a.jpg");

        var media = mediaService.summary(FIRST).orElseThrow();

        assertEquals(FIRST, media.mediaId());
        assertTrue(media.assets().getFirst().url().contains("/preview/a.jpg"));
    }

    @Test
    void summary_mediaInTheTrashOrMissing_returnsNothing() {
        mediaUtil.insertMedia(FIRST);
        mediaTrashService.delete(List.of(FIRST));

        assertEquals(Optional.empty(), mediaService.summary(FIRST));
        assertEquals(Optional.empty(), mediaService.summary(SECOND));
    }
}
