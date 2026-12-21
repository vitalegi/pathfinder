package it.vitalegi.pathfinder.mapper;

import it.vitalegi.pathfinder.constant.MediaTagValueType;
import it.vitalegi.pathfinder.dto.AddMediaTagValueDto;
import it.vitalegi.pathfinder.dto.MediaTagDto;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;
import java.util.UUID;

/** Query statiche in annotazione; quelle con SQL dinamico in {@code MediaTagValueMapper.xml}. */
@Mapper
public interface MediaTagValueMapper {

    @Insert("""
            INSERT INTO media_tag_value (media_tag_id, media_id, tag_id, entry_source, value)
            VALUES (#{mediaTagId}, #{mediaId}, #{tagId}, #{entrySource}, #{value})
            """)
    void insert(AddMediaTagValueDto value);

    @Delete("DELETE FROM media_tag_value WHERE media_id = #{mediaId}")
    void deleteByMediaId(@Param("mediaId") UUID mediaId);

    @Delete("DELETE FROM media_tag_value WHERE media_id = #{mediaId} AND entry_source = #{entrySource}")
    void deleteByMediaIdAndEntrySource(@Param("mediaId") UUID mediaId, @Param("entrySource") MediaTagValueType entrySource);

    @Delete("DELETE FROM media_tag_value WHERE media_id = #{mediaId} AND tag_id = #{tagId} AND value = #{value}")
    void deleteValue(@Param("mediaId") UUID mediaId, @Param("tagId") UUID tagId, @Param("value") String value);

    @Delete("DELETE FROM media_tag_value WHERE media_id = #{mediaId} AND tag_id = #{tagId}")
    void deleteByMediaIdAndTagId(@Param("mediaId") UUID mediaId, @Param("tagId") UUID tagId);

    @Select("SELECT media_tag_id FROM media_tag_value WHERE media_id = #{mediaId} AND tag_id = #{tagId}")
    UUID findMediaTagIdByMediaAndTag(@Param("mediaId") UUID mediaId, @Param("tagId") UUID tagId);

    /** XML: lista di id. */
    List<MediaTagDto> findByMediaIds(@Param("mediaIds") List<UUID> mediaIds);

    /** XML: lista di id. Ordinati per tagId e valore, così la risposta è stabile. */
    List<MediaTagValueRow> findValuesByMediaIds(@Param("mediaIds") List<UUID> mediaIds);
}
