package it.vitalegi.pathfinder.mapper;

import it.vitalegi.pathfinder.model.Media;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Mapper
public interface PicOfTheDayMapper {

    /**
     * Serializza la scelta del media del giorno fino alla fine della transazione: una richiesta concorrente
     * aspetta e poi trova il media già scelto. Il modo SHARE ROW EXCLUSIVE è in conflitto con se stesso ma non
     * blocca le letture.
     */
    @Update("LOCK TABLE pic_of_the_day IN SHARE ROW EXCLUSIVE MODE")
    void lock();

    /** Giorni dal più recente, a partire da {@code from} incluso, esclusi quelli con il media nel Cestino. */
    @Select("""
            SELECT p.day, p.media_id
            FROM pic_of_the_day p
            JOIN media m ON m.media_id = p.media_id
            WHERE p.day >= #{from} AND m.deleted_at IS NULL
            ORDER BY p.day DESC
            """)
    List<PicOfTheDayRow> findHistory(@Param("from") LocalDate from);

    /** I media dello storico da {@code from}, nello stesso ordine di {@link #findHistory}. */
    @Select("""
            SELECT m.*
            FROM pic_of_the_day p
            JOIN media m ON m.media_id = p.media_id
            WHERE p.day >= #{from} AND m.deleted_at IS NULL
            ORDER BY p.day DESC
            """)
    List<Media> findHistoryMedia(@Param("from") LocalDate from);

    /**
     * Sceglie a caso il media del giorno, preferendo quelli non mostrati da {@code from} in poi ({@code false}
     * viene prima di {@code true}); se il giorno ha già un media (finito nel Cestino) lo sostituisce.
     */
    @Insert("""
            INSERT INTO pic_of_the_day (day, media_id)
            SELECT #{day}, c.media_id
            FROM (
                SELECT m.media_id
                FROM media m
                WHERE m.deleted_at IS NULL
                ORDER BY m.media_id IN (
                    SELECT p.media_id FROM pic_of_the_day p WHERE p.day >= #{from} AND p.day < #{day}
                ), random()
                LIMIT 1
            ) c
            ON CONFLICT (day) DO UPDATE SET media_id = EXCLUDED.media_id, create_date = now()
            """)
    void chooseForDay(@Param("day") LocalDate day, @Param("from") LocalDate from);

    @Delete("DELETE FROM pic_of_the_day WHERE day < #{from}")
    void deleteBefore(@Param("from") LocalDate from);

    @Insert("INSERT INTO pic_of_the_day (day, media_id) VALUES (#{day}, #{mediaId})")
    void insert(@Param("day") LocalDate day, @Param("mediaId") UUID mediaId);

    @Select("SELECT day FROM pic_of_the_day ORDER BY day DESC")
    List<LocalDate> findDays();

    @Delete("DELETE FROM pic_of_the_day")
    void deleteAll();
}
