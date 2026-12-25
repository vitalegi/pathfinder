package it.vitalegi.pathfinder.service;

import it.vitalegi.pathfinder.dto.MediaSummaryDto;
import it.vitalegi.pathfinder.dto.PicOfTheDayDto;
import it.vitalegi.pathfinder.mapper.PicOfTheDayRow;
import it.vitalegi.pathfinder.repository.PicOfTheDayRepository;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * "Pic of the day": un media al giorno, uguale per tutti gli utenti, scelto a caso alla prima richiesta del giorno
 * evitando quelli mostrati nell'ultimo anno. Lo storico tiene {@link PicOfTheDayRepository#HISTORY_DAYS} giorni.
 */
@ApplicationScoped
public class PicOfTheDayService {

    /** Da questo giorno ogni giorno ha il suo media, anche se nessuno ha aperto la sezione. */
    public static final LocalDate FIRST_DAY = LocalDate.of(2026, 12, 23);

    @Inject
    PicOfTheDayRepository picOfTheDayRepository;
    @Inject
    MediaService mediaService;

    /**
     * Storico dal giorno più recente, oggi compreso; i giorni con il media nel Cestino non compaiono, tranne oggi,
     * per cui se ne sceglie un altro. Dal {@link #FIRST_DAY} i giorni in cui nessuno ha aperto la sezione si
     * riempiono alla prima richiesta, dal più vecchio, così ognuno evita i media dei giorni prima. Vuoto solo se non
     * c'è nessun media.
     */
    @Transactional
    public List<PicOfTheDayDto> history(LocalDate today) {
        if (!daysToChoose(today).isEmpty()) {
            // lock e rilettura: se un'altra richiesta li ha appena scelti, valgono i suoi
            picOfTheDayRepository.lock();
            var days = daysToChoose(today);
            if (!days.isEmpty()) {
                days.forEach(picOfTheDayRepository::chooseForDay);
                picOfTheDayRepository.deleteOutsideHistory(today);
            }
        }
        List<PicOfTheDayRow> rows = picOfTheDayRepository.findHistory(today);
        Map<UUID, MediaSummaryDto> media = mediaService.toSummaries(picOfTheDayRepository.findHistoryMedia(today))
                .stream().collect(Collectors.toMap(MediaSummaryDto::mediaId, m -> m, (a, b) -> a));
        return rows.stream().map(r -> new PicOfTheDayDto(r.day(), media.get(r.mediaId()))).toList();
    }

    /**
     * Giorni senza media, dal più vecchio: quelli passati dal {@link #FIRST_DAY} (non più indietro dello storico)
     * mai salvati, e oggi se manca o se il suo media è nel Cestino. Un giorno passato con il media nel Cestino resta
     * com'è (non si mostra).
     */
    private List<LocalDate> daysToChoose(LocalDate today) {
        var saved = Set.copyOf(picOfTheDayRepository.findDays());
        var from = FIRST_DAY.isAfter(PicOfTheDayRepository.historyStart(today))
                ? FIRST_DAY : PicOfTheDayRepository.historyStart(today);
        var days = new ArrayList<LocalDate>();
        for (var day = from; day.isBefore(today); day = day.plusDays(1)) {
            if (!saved.contains(day)) {
                days.add(day);
            }
        }
        if (!hasToday(today)) {
            days.add(today);
        }
        return days;
    }

    private boolean hasToday(LocalDate today) {
        var rows = picOfTheDayRepository.findHistory(today);
        return !rows.isEmpty() && rows.getFirst().day().equals(today);
    }
}
