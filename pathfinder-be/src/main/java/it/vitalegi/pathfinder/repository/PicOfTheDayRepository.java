package it.vitalegi.pathfinder.repository;

import it.vitalegi.pathfinder.mapper.PicOfTheDayMapper;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@ApplicationScoped
public class PicOfTheDayRepository {

    /** Quanti media del giorno si tengono, e quindi per quanti giorni un media non viene riproposto. */
    public static final int HISTORY_SIZE = 30;

    @Inject
    PicOfTheDayMapper mapper;

    public Optional<UUID> findMediaIdByDay(LocalDate day) {
        return Optional.ofNullable(mapper.findMediaIdByDay(day));
    }

    public Optional<UUID> pickRandomMediaId() {
        return Optional.ofNullable(mapper.pickRandomMediaId(HISTORY_SIZE));
    }

    public void insertIfAbsent(LocalDate day, UUID mediaId) {
        mapper.insertIfAbsent(day, mediaId);
    }

    public void deleteOldEntries() {
        mapper.deleteAllButLatest(HISTORY_SIZE);
    }

    /** Media mostrati, dal più recente. */
    public List<UUID> findRecentMediaIds() {
        return mapper.findMediaIdsByDayDesc();
    }

    public void deleteAll() {
        mapper.deleteAll();
    }
}
