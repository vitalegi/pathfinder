package it.vitalegi.pathfinder.repository;

import it.vitalegi.pathfinder.mapper.PicOfTheDayMapper;
import it.vitalegi.pathfinder.mapper.PicOfTheDayRow;
import it.vitalegi.pathfinder.model.Media;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@ApplicationScoped
public class PicOfTheDayRepository {

    /** Giorni di storico, oggi compreso: sono anche i giorni in cui un media mostrato non viene riproposto. */
    public static final int HISTORY_DAYS = 365;

    @Inject
    PicOfTheDayMapper mapper;

    /** Primo giorno dello storico che finisce oggi. */
    public static LocalDate historyStart(LocalDate today) {
        return today.minusDays(HISTORY_DAYS - 1L);
    }

    public void lock() {
        mapper.lock();
    }

    public List<PicOfTheDayRow> findHistory(LocalDate today) {
        return mapper.findHistory(historyStart(today));
    }

    public List<Media> findHistoryMedia(LocalDate today) {
        return mapper.findHistoryMedia(historyStart(today));
    }

    public void chooseForDay(LocalDate day) {
        mapper.chooseForDay(day, historyStart(day));
    }

    public void deleteOutsideHistory(LocalDate today) {
        mapper.deleteBefore(historyStart(today));
    }

    public void insert(LocalDate day, UUID mediaId) {
        mapper.insert(day, mediaId);
    }

    /** Giorni salvati, dal più recente, compresi quelli con il media nel Cestino. */
    public List<LocalDate> findDays() {
        return mapper.findDays();
    }

    public void deleteAll() {
        mapper.deleteAll();
    }
}
