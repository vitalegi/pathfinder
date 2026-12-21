package it.vitalegi.pathfinder.mapper;

import it.vitalegi.pathfinder.constant.TagSourceType;
import it.vitalegi.pathfinder.dto.AddTagDto;
import it.vitalegi.pathfinder.repository.TagValueRow;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;
import java.util.UUID;

@Mapper
public interface TagMapper {

    @Select("SELECT tag_id FROM tag WHERE source = #{source} AND namespace = #{namespace} AND name = #{name}")
    UUID findId(@Param("source") TagSourceType source, @Param("namespace") String namespace, @Param("name") String name);

    @Insert("INSERT INTO tag (tag_id, source, namespace, name) VALUES (#{tagId}, #{source}, #{namespace}, #{name})")
    void insert(AddTagDto tag);

    @Select("SELECT tag_id, source, namespace, name FROM tag WHERE tag_id = #{tagId}")
    AddTagDto findById(@Param("tagId") UUID tagId);

    @Delete("DELETE FROM tag WHERE tag_id = #{tagId}")
    void deleteById(@Param("tagId") UUID tagId);

    @Delete("DELETE FROM tag")
    void deleteAll();

    /** Valori distinti di ogni tag, esclusi quelli del namespace EXIF e quelli dei soli media nel Cestino, per il pannello dei filtri. */
    @Select("""
            SELECT DISTINCT t.namespace, t.tag_id, t.name, t.source, v.value
            FROM tag t
            JOIN media_tag_value v ON v.tag_id = t.tag_id
            JOIN media m ON m.media_id = v.media_id
            WHERE t.namespace <> 'EXIF' AND m.deleted_at IS NULL
            ORDER BY t.namespace, t.name, v.value
            """)
    List<TagValueRow> findAllTagValues();
}
