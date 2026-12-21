package it.vitalegi.pathfinder.mapper;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;
import java.util.UUID;

/** Valori automatici tolti a mano da un media: l'ingestion non li rimette. */
@Mapper
public interface MediaTagValueRemovedMapper {

    @Insert("""
            INSERT INTO media_tag_value_removed (media_id, tag_id, value) VALUES (#{mediaId}, #{tagId}, #{value})
            ON CONFLICT DO NOTHING
            """)
    void insert(@Param("mediaId") UUID mediaId, @Param("tagId") UUID tagId, @Param("value") String value);

    @Delete("DELETE FROM media_tag_value_removed WHERE media_id = #{mediaId} AND tag_id = #{tagId} AND value = #{value}")
    void delete(@Param("mediaId") UUID mediaId, @Param("tagId") UUID tagId, @Param("value") String value);

    /** Coppie "tagId|valore" tolte dal media. */
    @Select("SELECT tag_id || '|' || value FROM media_tag_value_removed WHERE media_id = #{mediaId}")
    List<String> findKeys(@Param("mediaId") UUID mediaId);
}
