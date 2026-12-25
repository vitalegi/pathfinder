package it.vitalegi.pathfinder.service;

import io.quarkus.test.junit.QuarkusTest;
import it.vitalegi.pathfinder.constant.Kind;
import it.vitalegi.pathfinder.constant.MediaAssetType;
import it.vitalegi.pathfinder.dto.PicOfTheDayDto;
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
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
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
    @Inject
    MediaTrashService mediaTrashService;

    @BeforeEach
    @AfterEach
    void cleanup() {
        picOfTheDayRepository.deleteAll();
        mediaUtil.cleanup();
    }

    private List<UUID> insertMedia(int count) {
        var ids = new ArrayList<UUID>();
        for (int i = 0; i < count; i++) {
            ids.add(mediaUtil.insertMedia());
        }
        return ids;
    }

    private static List<LocalDate> days(List<PicOfTheDayDto> history) {
        return history.stream().map(PicOfTheDayDto::day).toList();
    }

    private static List<UUID> mediaIds(List<PicOfTheDayDto> history) {
        return history.stream().map(p -> p.media().mediaId()).toList();
    }

    @Test
    void history_noMedia_isEmptyAndSavesNothing() {
        assertTrue(picOfTheDayService.history(TODAY).isEmpty());
        assertTrue(picOfTheDayRepository.findDays().isEmpty());
    }

    @Test
    void history_firstRequestOfTheDay_choosesOneMediaForToday() {
        var all = insertMedia(5);

        var history = picOfTheDayService.history(TODAY);

        assertEquals(List.of(TODAY), days(history));
        assertTrue(all.contains(history.getFirst().media().mediaId()));
    }

    @Test
    void history_calledTwiceOnSameDay_keepsTheSameMedia() {
        insertMedia(20);

        var first = mediaIds(picOfTheDayService.history(TODAY));
        var second = mediaIds(picOfTheDayService.history(TODAY));

        assertEquals(first, second);
        assertEquals(List.of(TODAY), picOfTheDayRepository.findDays());
    }

    @Test
    void history_returnsThePastDaysFromTheMostRecent() {
        var media = insertMedia(3);
        picOfTheDayRepository.insert(TODAY.minusDays(2), media.get(0));
        picOfTheDayRepository.insert(TODAY.minusDays(1), media.get(1));

        var history = picOfTheDayService.history(TODAY);

        assertEquals(List.of(TODAY, TODAY.minusDays(1), TODAY.minusDays(2)), days(history));
        assertEquals(media.get(2), history.getFirst().media().mediaId());
        assertEquals(List.of(media.get(1), media.get(0)), mediaIds(history).subList(1, 3));
    }

    @Test
    void history_returnsMediaWithSignedAssets() {
        var mediaId = mediaUtil.insertMedia(Kind.IMAGE, "a.jpg", Instant.parse("2024-01-01T00:00:00Z"));
        mediaUtil.insertAsset(mediaId, MediaAssetType.PREVIEW, Kind.IMAGE, "preview/a.jpg");

        var pic = picOfTheDayService.history(TODAY).getFirst().media();

        assertEquals("a.jpg", pic.filename());
        assertTrue(pic.assets().getFirst().url().contains("preview/a.jpg"));
    }

    @Test
    void history_avoidsMediaShownInTheLastYear() {
        var shown = insertMedia(30);
        for (int i = 0; i < shown.size(); i++) {
            picOfTheDayRepository.insert(TODAY.minusDays(300 - i), shown.get(i));
        }
        var neverShown = insertMedia(1);

        var history = picOfTheDayService.history(TODAY);

        assertEquals(neverShown.getFirst(), history.getFirst().media().mediaId());
    }

    @Test
    void history_everyMediaAlreadyShown_picksOneAnyway() {
        var shown = insertMedia(2);
        picOfTheDayRepository.insert(TODAY.minusDays(2), shown.get(0));
        picOfTheDayRepository.insert(TODAY.minusDays(1), shown.get(1));

        var history = picOfTheDayService.history(TODAY);

        assertEquals(3, history.size());
        assertTrue(shown.contains(history.getFirst().media().mediaId()));
    }

    @Test
    void history_keepsOneYearOfDays() {
        var media = insertMedia(3);
        picOfTheDayRepository.insert(TODAY.minusDays(365), media.get(0));
        picOfTheDayRepository.insert(TODAY.minusDays(364), media.get(1));

        var history = picOfTheDayService.history(TODAY);

        assertEquals(List.of(TODAY, TODAY.minusDays(364)), days(history));
        assertFalse(picOfTheDayRepository.findDays().contains(TODAY.minusDays(365)));
    }

    @Test
    void history_neverChoosesMediaInTheTrash() {
        var media = insertMedia(2);
        mediaTrashService.delete(List.of(media.get(0)));

        var history = picOfTheDayService.history(TODAY);

        assertEquals(List.of(media.get(1)), mediaIds(history));
    }

    @Test
    void history_pastDayWithMediaInTheTrash_isLeftOut() {
        var media = insertMedia(2);
        picOfTheDayRepository.insert(TODAY.minusDays(1), media.get(0));
        mediaTrashService.delete(List.of(media.get(0)));

        var history = picOfTheDayService.history(TODAY);

        assertEquals(List.of(TODAY), days(history));
    }

    @Test
    void history_todaysMediaMovedToTheTrash_isReplaced() {
        var media = insertMedia(2);
        var chosen = picOfTheDayService.history(TODAY).getFirst().media().mediaId();
        mediaTrashService.delete(List.of(chosen));

        var history = picOfTheDayService.history(TODAY);

        assertEquals(List.of(TODAY), days(history));
        assertNotEquals(chosen, history.getFirst().media().mediaId());
        assertEquals(Set.copyOf(media), Set.of(chosen, history.getFirst().media().mediaId()));
    }

    @Test
    void history_daysWithoutARequest_areFilledFromTheFirstDayOnwards() {
        var media = insertMedia(10);
        var today = PicOfTheDayService.FIRST_DAY.plusDays(4);

        var history = picOfTheDayService.history(today);

        assertEquals(List.of(today, today.minusDays(1), today.minusDays(2), today.minusDays(3),
                PicOfTheDayService.FIRST_DAY), days(history));
        assertEquals(5, Set.copyOf(mediaIds(history)).size());
        assertTrue(media.containsAll(mediaIds(history)));
    }

    @Test
    void history_filledDays_keepTheirMedia() {
        var media = insertMedia(10);
        var first = PicOfTheDayService.FIRST_DAY;
        picOfTheDayRepository.insert(first.plusDays(1), media.getFirst());

        var history = picOfTheDayService.history(first.plusDays(3));

        assertEquals(List.of(first.plusDays(3), first.plusDays(2), first.plusDays(1), first), days(history));
        assertEquals(media.getFirst(), history.get(2).media().mediaId());
        assertFalse(mediaIds(history).subList(0, 2).contains(media.getFirst()));
        assertFalse(mediaIds(history).subList(3, 4).contains(media.getFirst()));
    }

    @Test
    void history_daysBeforeTheFirstDay_areNotFilled() {
        insertMedia(5);
        var first = PicOfTheDayService.FIRST_DAY;

        var history = picOfTheDayService.history(first.plusDays(1));

        assertEquals(List.of(first.plusDays(1), first), days(history));
        assertEquals(List.of(first.plusDays(1), first), picOfTheDayRepository.findDays());
    }

    @Test
    void history_pastDayWithMediaInTheTrash_isNotFilledAgain() {
        var media = insertMedia(10);
        var first = PicOfTheDayService.FIRST_DAY;
        picOfTheDayRepository.insert(first.plusDays(1), media.getFirst());
        mediaTrashService.delete(List.of(media.getFirst()));

        var history = picOfTheDayService.history(first.plusDays(2));

        assertEquals(List.of(first.plusDays(2), first), days(history));
        assertEquals(3, picOfTheDayRepository.findDays().size());
    }
}
