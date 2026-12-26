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

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Query statiche in annotazione; quelle con SQL dinamico in {@code MediaMapper.xml}. */
@Mapper
public interface MediaMapper {

    /** Anche se è nel Cestino. */
    @Select("SELECT * FROM media WHERE sha256 = #{sha256}")
    Media findBySha256(@Param("sha256") String sha256);

    /** Anche se è nel Cestino. */
    @Select("SELECT * FROM media WHERE media_id = #{mediaId}")
    Media findById(@Param("mediaId") UUID mediaId);

    /**
     * Primo media fuori dal Cestino con id maggiore o uguale a quello dato. Gli id sono UUID casuali: partendo da un
     * UUID casuale si sceglie un media a caso con una sola lettura dell'indice della chiave primaria.
     */
    @Select("SELECT * FROM media WHERE deleted_at IS NULL AND media_id >= #{from} ORDER BY media_id LIMIT 1")
    Media findFirstFrom(@Param("from") UUID from);

    /** Primo media fuori dal Cestino nell'ordine degli id. */
    @Select("SELECT * FROM media WHERE deleted_at IS NULL ORDER BY media_id LIMIT 1")
    Media findFirst();

    /** Media nel Cestino eliminati prima dell'istante dato (scaduti). */
    @Select("SELECT * FROM media WHERE deleted_at < #{before}")
    List<Media> findDeletedBefore(@Param("before") Instant before);

    /** XML: Cestino dal più recente, a cursore su (deleted_at, media_id). */
    List<Media> findTrash(@Param("cursorDeletedAt") Instant cursorDeletedAt, @Param("cursorMediaId") UUID cursorMediaId,
                          @Param("limit") int limit);

    /** XML: segna come "interessanti" i media indicati non ancora segnati. */
    void markInteresting(@Param("mediaIds") List<UUID> mediaIds, @Param("at") Instant at);

    /** XML: toglie il segno "interessante" ai media indicati. */
    void unmarkInteresting(@Param("mediaIds") List<UUID> mediaIds);

    /** XML: sposta nel Cestino i media indicati non ancora eliminati. */
    void softDelete(@Param("mediaIds") List<UUID> mediaIds, @Param("deletedAt") Instant deletedAt);

    /** XML: toglie dal Cestino i media indicati. */
    void restore(@Param("mediaIds") List<UUID> mediaIds);

    /** XML: i media indicati che sono nel Cestino. */
    List<Media> findDeletedByIds(@Param("mediaIds") List<UUID> mediaIds);

    /** XML: i media indicati fuori dal Cestino, in nessun ordine particolare. */
    List<Media> findVisibleByIds(@Param("mediaIds") List<UUID> mediaIds);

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
                gps_latitude = CASE WHEN gps_edited THEN gps_latitude ELSE #{media.gpsLatitude} END,
                gps_longitude = CASE WHEN gps_edited THEN gps_longitude ELSE #{media.gpsLongitude} END,
                gps_altitude = CASE WHEN gps_edited THEN gps_altitude ELSE #{media.gpsAltitude} END,
                width = #{media.width},
                height = #{media.height},
                size_bytes = #{media.sizeBytes},
                duration_milliseconds = #{media.durationMilliseconds},
                content_type = #{media.contentType},
                taken_at = CASE WHEN taken_at_edited THEN taken_at ELSE #{media.takenAt} END,
                sha256 = #{media.sha256},
                pipeline_version = #{media.pipelineVersion},
                last_updated = now()
            WHERE media_id = #{mediaId}
            """)
    void update(@Param("mediaId") UUID mediaId, @Param("media") AddMediaDto media);

    /** Data di scatto modificata dall'app: da qui in poi l'ingestion non la riscrive. */
    @Update("UPDATE media SET taken_at = #{takenAt}, taken_at_edited = TRUE, last_updated = now() WHERE media_id = #{mediaId}")
    void updateTakenAt(@Param("mediaId") UUID mediaId, @Param("takenAt") Instant takenAt);

    /** Posizione modificata (o tolta) dall'app: da qui in poi l'ingestion non la riscrive. */
    @Update("""
            UPDATE media SET gps_latitude = #{latitude}, gps_longitude = #{longitude}, gps_altitude = #{altitude},
                             gps_edited = TRUE, last_updated = now()
            WHERE media_id = #{mediaId}
            """)
    void updateGps(@Param("mediaId") UUID mediaId, @Param("latitude") Double latitude, @Param("longitude") Double longitude,
                   @Param("altitude") Double altitude);

    @Delete("DELETE FROM media WHERE media_id = #{mediaId}")
    void deleteById(@Param("mediaId") UUID mediaId);

    @Delete("DELETE FROM media")
    void deleteAll();

    /** XML: lista di id, esclusi i media nel Cestino. */
    List<MediaDto> findByMediaIds(@Param("mediaIds") List<UUID> mediaIds);

    /** XML: filtri opzionali, cursore e ordinamento. */
    List<Media> search(MediaSearchCriteria criteria);

    /** Mappa: media con posizione raggruppati nelle celle della griglia (XML). */
    List<MediaMapCellRow> mapCells(MediaSearchCriteria criteria);
}
