package it.vitalegi.pathfinder.repository;

import it.vitalegi.pathfinder.mapper.PicsOfTheDayMapper;
import it.vitalegi.pathfinder.model.Media;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@ApplicationScoped
public class PicsOfTheDayRepository {

    /** Quanti media si mostrano ogni giorno. */
    public static final int PICS_PER_DAY = 10;
    /** Per quanti giorni un media mostrato non viene riproposto, e quindi quanti giorni di storico si tengono. */
    public static final int HISTORY_DAYS = 30;

    @Inject
    PicsOfTheDayMapper mapper;

    public void lock() {
        mapper.lock();
    }

    /** Media del giorno, nell'ordine in cui sono stati scelti. */
    public List<Media> findMediaByDay(LocalDate day) {
        return mapper.findMediaByDay(day);
    }

    public void chooseForDay(LocalDate day) {
        mapper.chooseForDay(day, PICS_PER_DAY, HISTORY_DAYS);
    }

    public void deleteOldEntries(LocalDate today) {
        mapper.deleteOlderThan(today, HISTORY_DAYS);
    }

    public void insert(LocalDate day, int position, UUID mediaId) {
        mapper.insert(day, position, mediaId);
    }

    /** Giorni nello storico, dal più recente. */
    public List<LocalDate> findDays() {
        return mapper.findDays();
    }

    public void deleteAll() {
        mapper.deleteAll();
    }
}
