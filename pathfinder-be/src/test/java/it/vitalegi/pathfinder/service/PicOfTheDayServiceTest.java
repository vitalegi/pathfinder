package it.vitalegi.pathfinder.service;

import io.quarkus.test.junit.QuarkusTest;
import it.vitalegi.pathfinder.constant.Kind;
import it.vitalegi.pathfinder.constant.MediaAssetType;
import it.vitalegi.pathfinder.dto.MediaSummaryDto;
import it.vitalegi.pathfinder.repository.PicOfTheDayRepository;
import it.vitalegi.pathfinder.util.MediaUtil;
import jakarta.inject.Inject;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@QuarkusTest
class PicOfTheDayServiceTest {

    private static final LocalDate TODAY = LocalDate.parse("2026-12-13");

    @Inject
    PicOfTheDayService picOfTheDayService;
    @Inject
    PicOfTheDayRepository picOfTheDayRepository;
    @Inject
    MediaUtil mediaUtil;

    @BeforeEach
    @AfterEach
    void cleanup() {
        picOfTheDayRepository.deleteAll();
        mediaUtil.cleanup();
    }

    @Test
    void getPicOfTheDay_noMedia_returnsEmpty() {
        assertTrue(picOfTheDayService.getPicOfTheDay(TODAY).isEmpty());
        assertTrue(picOfTheDayRepository.findRecentMediaIds().isEmpty());
    }

    @Test
    void getPicOfTheDay_calledTwiceOnSameDay_returnsSameMediaAndSavesIt() {
        for (int i = 0; i < 10; i++) {
            mediaUtil.insertMedia();
        }

        var first = picOfTheDayService.getPicOfTheDay(TODAY).orElseThrow();
        var second = picOfTheDayService.getPicOfTheDay(TODAY).orElseThrow();

        assertEquals(first.mediaId(), second.mediaId());
        assertEquals(List.of(first.mediaId()), picOfTheDayRepository.findRecentMediaIds());
    }

    @Test
    void getPicOfTheDay_returnsMediaWithSignedAssets() {
        var mediaId = mediaUtil.insertMedia(Kind.IMAGE, "a.jpg", Instant.parse("2024-01-01T00:00:00Z"));
        mediaUtil.insertAsset(mediaId, MediaAssetType.PREVIEW, Kind.IMAGE, "preview/a.jpg");

        MediaSummaryDto pic = picOfTheDayService.getPicOfTheDay(TODAY).orElseThrow();

        assertEquals(mediaId, pic.mediaId());
        assertEquals("a.jpg", pic.filename());
        assertTrue(pic.assets().getFirst().url().contains("preview/a.jpg"));
    }

    @Test
    void getPicOfTheDay_excludesMediaShownInTheLast30Days() {
        var shown = new ArrayList<UUID>();
        for (int i = 0; i < 30; i++) {
            var mediaId = mediaUtil.insertMedia();
            shown.add(mediaId);
            picOfTheDayRepository.insertIfAbsent(TODAY.minusDays(30 - i), mediaId);
        }
        var neverShown = mediaUtil.insertMedia();

        var pic = picOfTheDayService.getPicOfTheDay(TODAY).orElseThrow();

        assertEquals(neverShown, pic.mediaId());
    }

    @Test
    void getPicOfTheDay_allMediaShownRecently_stillReturnsOne() {
        var a = mediaUtil.insertMedia();
        var b = mediaUtil.insertMedia();
        picOfTheDayRepository.insertIfAbsent(TODAY.minusDays(2), a);
        picOfTheDayRepository.insertIfAbsent(TODAY.minusDays(1), b);

        var pic = picOfTheDayService.getPicOfTheDay(TODAY).orElseThrow();

        assertTrue(List.of(a, b).contains(pic.mediaId()));
    }

    @Test
    void getPicOfTheDay_keepsOnlyTheLast30Days() {
        var oldest = mediaUtil.insertMedia();
        picOfTheDayRepository.insertIfAbsent(TODAY.minusDays(30), oldest);
        for (int i = 1; i < 30; i++) {
            picOfTheDayRepository.insertIfAbsent(TODAY.minusDays(30 - i), mediaUtil.insertMedia());
        }
        mediaUtil.insertMedia();

        var pic = picOfTheDayService.getPicOfTheDay(TODAY).orElseThrow();

        var recent = picOfTheDayRepository.findRecentMediaIds();
        assertEquals(30, recent.size());
        assertEquals(pic.mediaId(), recent.getFirst());
        assertFalse(recent.contains(oldest));
    }
}
