package it.vitalegi.pathfinder.service;

import io.quarkus.test.junit.QuarkusTest;
import it.vitalegi.pathfinder.constant.Kind;
import it.vitalegi.pathfinder.constant.MediaAssetType;
import it.vitalegi.pathfinder.dto.MediaSummaryDto;
import it.vitalegi.pathfinder.repository.PicsOfTheDayRepository;
import it.vitalegi.pathfinder.util.MediaUtil;
import jakarta.inject.Inject;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@QuarkusTest
class PicsOfTheDayServiceTest {

    private static final LocalDate TODAY = LocalDate.parse("2026-12-13");

    @Inject
    PicsOfTheDayService picsOfTheDayService;
    @Inject
    PicsOfTheDayRepository picsOfTheDayRepository;
    @Inject
    MediaUtil mediaUtil;
    @Inject
    MediaTrashService mediaTrashService;

    @BeforeEach
    @AfterEach
    void cleanup() {
        picsOfTheDayRepository.deleteAll();
        mediaUtil.cleanup();
    }

    private List<UUID> insertMedia(int count) {
        var ids = new ArrayList<UUID>();
        for (int i = 0; i < count; i++) {
            ids.add(mediaUtil.insertMedia());
        }
        return ids;
    }

    private static List<UUID> ids(List<MediaSummaryDto> pics) {
        return pics.stream().map(MediaSummaryDto::mediaId).toList();
    }

    @Test
    void getPicsOfTheDay_noMedia_returnsEmptyAndSavesNothing() {
        assertTrue(picsOfTheDayService.getPicsOfTheDay(TODAY).isEmpty());
        assertTrue(picsOfTheDayRepository.findDays().isEmpty());
    }

    @Test
    void getPicsOfTheDay_calledTwiceOnSameDay_returnsSameTwelveDistinctMediaInSameOrder() {
        insertMedia(25);

        var first = ids(picsOfTheDayService.getPicsOfTheDay(TODAY));
        var second = ids(picsOfTheDayService.getPicsOfTheDay(TODAY));

        assertEquals(12, first.size());
        assertEquals(12, new HashSet<>(first).size());
        assertEquals(first, second);
        assertEquals(List.of(TODAY), picsOfTheDayRepository.findDays());
    }

    @Test
    void getPicsOfTheDay_fewerThanTwelveMedia_returnsAllOfThem() {
        var all = insertMedia(3);

        var pics = ids(picsOfTheDayService.getPicsOfTheDay(TODAY));

        assertEquals(Set.copyOf(all), Set.copyOf(pics));
        assertEquals(3, pics.size());
    }

    @Test
    void getPicsOfTheDay_returnsMediaWithSignedAssets() {
        var mediaId = mediaUtil.insertMedia(Kind.IMAGE, "a.jpg", Instant.parse("2024-01-01T00:00:00Z"));
        mediaUtil.insertAsset(mediaId, MediaAssetType.PREVIEW, Kind.IMAGE, "preview/a.jpg");

        var pic = picsOfTheDayService.getPicsOfTheDay(TODAY).getFirst();

        assertEquals(mediaId, pic.mediaId());
        assertEquals("a.jpg", pic.filename());
        assertTrue(pic.assets().getFirst().url().contains("preview/a.jpg"));
    }

    @Test
    void getPicsOfTheDay_excludesMediaShownInTheLast30Days() {
        var shown = insertMedia(30);
        for (int i = 0; i < shown.size(); i++) {
            picsOfTheDayRepository.insert(TODAY.minusDays(30 - i), 0, shown.get(i));
        }
        var neverShown = insertMedia(12);

        var pics = ids(picsOfTheDayService.getPicsOfTheDay(TODAY));

        assertEquals(Set.copyOf(neverShown), Set.copyOf(pics));
    }

    @Test
    void getPicsOfTheDay_notEnoughUnseenMedia_fillsWithRecentlyShownOnes() {
        var shown = insertMedia(5);
        for (int i = 0; i < shown.size(); i++) {
            picsOfTheDayRepository.insert(TODAY.minusDays(1), i, shown.get(i));
        }
        var neverShown = insertMedia(9);

        var pics = ids(picsOfTheDayService.getPicsOfTheDay(TODAY));

        assertEquals(12, pics.size());
        assertTrue(pics.containsAll(neverShown));
    }

    @Test
    void getPicsOfTheDay_keepsOnlyTheLast30DaysOfHistory() {
        var media = insertMedia(12);
        picsOfTheDayRepository.insert(TODAY.minusDays(31), 0, media.get(0));
        picsOfTheDayRepository.insert(TODAY.minusDays(30), 0, media.get(1));

        picsOfTheDayService.getPicsOfTheDay(TODAY);

        var days = picsOfTheDayRepository.findDays();
        assertFalse(days.contains(TODAY.minusDays(31)));
        assertEquals(List.of(TODAY, TODAY.minusDays(30)), days);
    }

    @Test
    void getPicsOfTheDay_neverShowsMediaInTheTrash() {
        var media = insertMedia(3);
        mediaTrashService.delete(List.of(media.get(0)));

        var pics = ids(picsOfTheDayService.getPicsOfTheDay(TODAY));

        assertEquals(Set.of(media.get(1), media.get(2)), Set.copyOf(pics));
    }

    @Test
    void getPicsOfTheDay_mediaDeletedAfterTheChoice_disappears() {
        var media = insertMedia(3);
        picsOfTheDayService.getPicsOfTheDay(TODAY);
        mediaTrashService.delete(List.of(media.get(0)));

        var pics = ids(picsOfTheDayService.getPicsOfTheDay(TODAY));

        assertEquals(Set.of(media.get(1), media.get(2)), Set.copyOf(pics));
    }
}
