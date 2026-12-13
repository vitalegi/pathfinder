package it.vitalegi.pathfinder.service;

import it.vitalegi.pathfinder.dto.MediaSummaryDto;
import it.vitalegi.pathfinder.repository.MediaRepository;
import it.vitalegi.pathfinder.repository.PicOfTheDayRepository;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * "Pic of the day": un media per giorno, uguale per tutti gli utenti. Si sceglie a caso alla prima richiesta del
 * giorno, escludendo gli ultimi {@link PicOfTheDayRepository#HISTORY_SIZE} già mostrati.
 */
@ApplicationScoped
public class PicOfTheDayService {

    @Inject
    PicOfTheDayRepository picOfTheDayRepository;
    @Inject
    MediaRepository mediaRepository;
    @Inject
    MediaService mediaService;

    /** Vuoto solo se non c'è nessun media. */
    @Transactional
    public Optional<MediaSummaryDto> getPicOfTheDay(LocalDate day) {
        var mediaId = picOfTheDayRepository.findMediaIdByDay(day).or(() -> chooseForDay(day));
        return mediaId.flatMap(mediaRepository::findById) //
                .map(media -> mediaService.toSummaries(List.of(media)).getFirst());
    }

    private Optional<UUID> chooseForDay(LocalDate day) {
        var candidate = picOfTheDayRepository.pickRandomMediaId();
        if (candidate.isEmpty()) {
            return Optional.empty();
        }
        picOfTheDayRepository.insertIfAbsent(day, candidate.get());
        picOfTheDayRepository.deleteOldEntries();
        // rilettura: se un'altra richiesta ha scelto nello stesso momento, vale la sua scelta
        return picOfTheDayRepository.findMediaIdByDay(day);
    }
}
