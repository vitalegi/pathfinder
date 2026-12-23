package it.vitalegi.pathfinder.service;

import io.quarkus.test.junit.QuarkusTest;
import it.vitalegi.pathfinder.dto.MediaSearchRequestDto;
import it.vitalegi.pathfinder.dto.MediaSummaryDto;
import it.vitalegi.pathfinder.repository.MediaRepository;
import it.vitalegi.pathfinder.util.MediaUtil;
import jakarta.inject.Inject;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Media "interessanti" per i social (issue #76). */
@QuarkusTest
class MediaInterestingServiceTest {

    @Inject
    MediaInterestingService mediaInterestingService;
    @Inject
    MediaService mediaService;
    @Inject
    MediaRepository mediaRepository;
    @Inject
    MediaUtil mediaUtil;

    @AfterEach
    void cleanup() {
        mediaUtil.cleanup();
    }

    @Test
    void mark_theMediaBecomesInteresting() {
        var marked = mediaUtil.insertMedia();
        var other = mediaUtil.insertMedia();

        mediaInterestingService.mark(List.of(marked));

        assertTrue(mediaService.summary(marked).orElseThrow().interesting());
        assertFalse(mediaService.summary(other).orElseThrow().interesting());
    }

    @Test
    void mark_alreadyInteresting_keepsTheFirstMarkTime() {
        var mediaId = mediaUtil.insertMedia();
        mediaInterestingService.mark(List.of(mediaId));
        var first = mediaRepository.findById(mediaId).orElseThrow().interestingAt();

        mediaInterestingService.mark(List.of(mediaId));

        assertNotNull(first);
        assertEquals(first, mediaRepository.findById(mediaId).orElseThrow().interestingAt());
    }

    @Test
    void unmark_theMediaIsNoLongerInteresting() {
        var mediaId = mediaUtil.insertMedia();
        mediaInterestingService.mark(List.of(mediaId));

        mediaInterestingService.unmark(List.of(mediaId));

        assertFalse(mediaService.summary(mediaId).orElseThrow().interesting());
    }

    @Test
    void search_onlyInteresting_returnsTheMarkedMedia() {
        var marked = mediaUtil.insertMedia();
        mediaUtil.insertMedia();
        mediaInterestingService.mark(List.of(marked));

        var onlyInteresting = mediaService.search(search(true)).items();
        var all = mediaService.search(search(null)).items();

        assertEquals(List.of(marked), ids(onlyInteresting));
        assertEquals(2, all.size());
    }

    private static MediaSearchRequestDto search(Boolean interesting) {
        return new MediaSearchRequestDto(null, null, null, null, null, null, null, null, null, null, null, null, "desc", null, 50, null, null, interesting, null);
    }

    private static List<UUID> ids(List<MediaSummaryDto> items) {
        return items.stream().map(MediaSummaryDto::mediaId).toList();
    }
}
