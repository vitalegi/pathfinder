package it.vitalegi.pathfinder.mapper;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.Instant;

/** Contenuti (sha256) eliminati definitivamente dal Cestino. */
@Mapper
public interface PurgedMediaMapper {

    @Insert("INSERT INTO purged_media (sha256, purged_at) VALUES (#{sha256}, #{purgedAt}) ON CONFLICT (sha256) DO NOTHING")
    void insert(@Param("sha256") String sha256, @Param("purgedAt") Instant purgedAt);

    @Select("SELECT EXISTS (SELECT 1 FROM purged_media WHERE sha256 = #{sha256})")
    boolean exists(@Param("sha256") String sha256);

    @Delete("DELETE FROM purged_media")
    void deleteAll();
}
