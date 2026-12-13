package it.vitalegi.pathfinder.mapper;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Mapper
public interface PicOfTheDayMapper {

    @Select("SELECT media_id FROM pic_of_the_day WHERE day = #{day}")
    UUID findMediaIdByDay(@Param("day") LocalDate day);

    /**
     * Un media a caso, preferendo quelli che non sono tra gli ultimi {@code recent} mostrati: {@code false}
     * viene prima di {@code true}, quindi un media già mostrato esce solo se tutti lo sono stati.
     */
    @Select("""
            SELECT m.media_id
            FROM media m
            ORDER BY m.media_id IN (SELECT p.media_id FROM pic_of_the_day p ORDER BY p.day DESC LIMIT #{recent}), random()
            LIMIT 1
            """)
    UUID pickRandomMediaId(@Param("recent") int recent);

    /** Se due richieste scelgono insieme, vince la prima: l'altra non inserisce nulla. */
    @Insert("INSERT INTO pic_of_the_day (day, media_id) VALUES (#{day}, #{mediaId}) ON CONFLICT (day) DO NOTHING")
    void insertIfAbsent(@Param("day") LocalDate day, @Param("mediaId") UUID mediaId);

    @Delete("DELETE FROM pic_of_the_day WHERE day NOT IN (SELECT day FROM pic_of_the_day ORDER BY day DESC LIMIT #{keep})")
    void deleteAllButLatest(@Param("keep") int keep);

    @Select("SELECT media_id FROM pic_of_the_day ORDER BY day DESC")
    List<UUID> findMediaIdsByDayDesc();

    @Delete("DELETE FROM pic_of_the_day")
    void deleteAll();
}
