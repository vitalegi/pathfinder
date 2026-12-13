package it.vitalegi.pathfinder.service;

import it.vitalegi.pathfinder.dto.MediaSummaryDto;
import it.vitalegi.pathfinder.repository.PicsOfTheDayRepository;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;

import java.time.LocalDate;
import java.util.List;

/**
 * "Pics of the day": {@link PicsOfTheDayRepository#PICS_PER_DAY} media per giorno, uguali per tutti gli utenti.
 * Si scelgono a caso alla prima richiesta del giorno, evitando quelli mostrati negli ultimi
 * {@link PicsOfTheDayRepository#HISTORY_DAYS} giorni.
 */
@ApplicationScoped
public class PicsOfTheDayService {

    @Inject
    PicsOfTheDayRepository picsOfTheDayRepository;
    @Inject
    MediaService mediaService;

    /** Vuota solo se non c'è nessun media. */
    @Transactional
    public List<MediaSummaryDto> getPicsOfTheDay(LocalDate day) {
        var media = picsOfTheDayRepository.findMediaByDay(day);
        if (media.isEmpty()) {
            // lock e rilettura: se un'altra richiesta li ha appena scelti, valgono i suoi
            picsOfTheDayRepository.lock();
            media = picsOfTheDayRepository.findMediaByDay(day);
            if (media.isEmpty()) {
                picsOfTheDayRepository.chooseForDay(day);
                picsOfTheDayRepository.deleteOldEntries(day);
                media = picsOfTheDayRepository.findMediaByDay(day);
            }
        }
        return mediaService.toSummaries(media);
    }
}
