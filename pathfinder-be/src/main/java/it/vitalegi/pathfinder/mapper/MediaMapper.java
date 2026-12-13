package it.vitalegi.pathfinder.mapper;

import it.vitalegi.pathfinder.dto.AddMediaDto;
import it.vitalegi.pathfinder.dto.MediaDto;
import it.vitalegi.pathfinder.model.Media;
import it.vitalegi.pathfinder.model.MediaSearchCriteria;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;
import java.util.UUID;

/** Query statiche in annotazione; quelle con SQL dinamico in {@code MediaMapper.xml}. */
@Mapper
public interface MediaMapper {

    @Select("SELECT * FROM media WHERE media_id = #{mediaId}")
    Media findById(@Param("mediaId") UUID mediaId);

    @Select("SELECT * FROM media WHERE sha256 = #{sha256}")
    Media findBySha256(@Param("sha256") String sha256);

    @Insert("""
            INSERT INTO media (media_id, filename, kind, gps_latitude, gps_longitude, gps_altitude, width, height,
                               size_bytes, duration_milliseconds, content_type, taken_at, sha256, pipeline_version,
                               create_date, last_updated)
            VALUES (#{mediaId}, #{filename}, #{kind}, #{gpsLatitude}, #{gpsLongitude}, #{gpsAltitude}, #{width}, #{height},
                    #{sizeBytes}, #{durationMilliseconds}, #{contentType}, #{takenAt}, #{sha256}, #{pipelineVersion},
                    now(), now())
            """)
    void insert(AddMediaDto media);

    @Update("""
            UPDATE media SET
                filename = #{media.filename},
                kind = #{media.kind},
                gps_latitude = #{media.gpsLatitude},
                gps_longitude = #{media.gpsLongitude},
                gps_altitude = #{media.gpsAltitude},
                width = #{media.width},
                height = #{media.height},
                size_bytes = #{media.sizeBytes},
                duration_milliseconds = #{media.durationMilliseconds},
                content_type = #{media.contentType},
                taken_at = #{media.takenAt},
                sha256 = #{media.sha256},
                pipeline_version = #{media.pipelineVersion},
                last_updated = now()
            WHERE media_id = #{mediaId}
            """)
    void update(@Param("mediaId") UUID mediaId, @Param("media") AddMediaDto media);

    @Delete("DELETE FROM media WHERE media_id = #{mediaId}")
    void deleteById(@Param("mediaId") UUID mediaId);

    @Delete("DELETE FROM media")
    void deleteAll();

    /** XML: lista di id. */
    List<MediaDto> findByMediaIds(@Param("mediaIds") List<UUID> mediaIds);

    /** XML: filtri opzionali, cursore e ordinamento. */
    List<Media> search(MediaSearchCriteria criteria);
}
