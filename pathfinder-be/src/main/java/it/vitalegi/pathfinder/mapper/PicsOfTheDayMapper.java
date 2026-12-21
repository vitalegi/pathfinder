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
public interface PicsOfTheDayMapper {

    /**
     * Serializza la scelta dei media del giorno fino alla fine della transazione: una richiesta concorrente
     * aspetta e poi trova i media già scelti. Il modo SHARE ROW EXCLUSIVE è in conflitto con se stesso ma non
     * blocca le letture.
     */
    @Update("LOCK TABLE pics_of_the_day IN SHARE ROW EXCLUSIVE MODE")
    void lock();

    @Select("""
            SELECT m.*
            FROM pics_of_the_day p
            JOIN media m ON m.media_id = p.media_id
            WHERE p.day = #{day} AND m.deleted_at IS NULL
            ORDER BY p.position
            """)
    List<Media> findMediaByDay(@Param("day") LocalDate day);

    /**
     * Sceglie a caso fino a {@code count} media e li salva per il giorno. Prima quelli non mostrati negli
     * ultimi {@code historyDays} giorni ({@code false} viene prima di {@code true}); i già mostrati servono
     * solo a completare i {@code count} se non ce ne sono abbastanza.
     */
    @Insert("""
            INSERT INTO pics_of_the_day (day, position, media_id)
            SELECT #{day}, (row_number() OVER () - 1)::smallint, c.media_id
            FROM (
                SELECT m.media_id
                FROM media m
                WHERE m.deleted_at IS NULL
                ORDER BY m.media_id IN (
                    SELECT p.media_id FROM pics_of_the_day p
                    WHERE p.day >= #{day}::date - #{historyDays}::int AND p.day < #{day}
                ), random()
                LIMIT #{count}
            ) c
            """)
    void chooseForDay(@Param("day") LocalDate day, @Param("count") int count, @Param("historyDays") int historyDays);

    @Delete("DELETE FROM pics_of_the_day WHERE day < #{day}::date - #{historyDays}::int")
    void deleteOlderThan(@Param("day") LocalDate day, @Param("historyDays") int historyDays);

    @Insert("INSERT INTO pics_of_the_day (day, position, media_id) VALUES (#{day}, #{position}, #{mediaId})")
    void insert(@Param("day") LocalDate day, @Param("position") int position, @Param("mediaId") UUID mediaId);

    @Select("SELECT DISTINCT day FROM pics_of_the_day ORDER BY day DESC")
    List<LocalDate> findDays();

    @Delete("DELETE FROM pics_of_the_day")
    void deleteAll();
}
