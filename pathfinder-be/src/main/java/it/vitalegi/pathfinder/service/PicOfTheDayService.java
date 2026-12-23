package it.vitalegi.pathfinder.service;

import it.vitalegi.pathfinder.dto.MediaSummaryDto;
import it.vitalegi.pathfinder.dto.PicOfTheDayDto;
import it.vitalegi.pathfinder.mapper.PicOfTheDayRow;
import it.vitalegi.pathfinder.repository.PicOfTheDayRepository;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * "Pic of the day": un media al giorno, uguale per tutti gli utenti, scelto a caso alla prima richiesta del giorno
 * evitando quelli mostrati nell'ultimo anno. Lo storico tiene {@link PicOfTheDayRepository#HISTORY_DAYS} giorni.
 */
@ApplicationScoped
public class PicOfTheDayService {

    @Inject
    PicOfTheDayRepository picOfTheDayRepository;
    @Inject
    MediaService mediaService;

    /**
     * Storico dal giorno più recente, oggi compreso; i giorni con il media nel Cestino non compaiono, tranne oggi,
     * per cui se ne sceglie un altro. Vuoto solo se non c'è nessun media.
     */
    @Transactional
    public List<PicOfTheDayDto> history(LocalDate today) {
        if (!hasToday(today)) {
            // lock e rilettura: se un'altra richiesta l'ha appena scelto, vale il suo
            picOfTheDayRepository.lock();
            if (!hasToday(today)) {
                picOfTheDayRepository.chooseForDay(today);
                picOfTheDayRepository.deleteOutsideHistory(today);
            }
        }
        List<PicOfTheDayRow> rows = picOfTheDayRepository.findHistory(today);
        Map<UUID, MediaSummaryDto> media = mediaService.toSummaries(picOfTheDayRepository.findHistoryMedia(today))
                .stream().collect(Collectors.toMap(MediaSummaryDto::mediaId, m -> m, (a, b) -> a));
        return rows.stream().map(r -> new PicOfTheDayDto(r.day(), media.get(r.mediaId()))).toList();
    }

    private boolean hasToday(LocalDate today) {
        var rows = picOfTheDayRepository.findHistory(today);
        return !rows.isEmpty() && rows.getFirst().day().equals(today);
    }
}
