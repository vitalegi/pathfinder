package it.vitalegi.pathfinder.mapper;

import it.vitalegi.pathfinder.dto.MediaTagValueDto;
import it.vitalegi.pathfinder.model.SocialPost;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;
import java.util.UUID;

@Mapper
public interface SocialPostMapper {

    @Insert("""
            INSERT INTO social_post (post_id, title, caption, publish_date, status)
            VALUES (#{postId}, #{title}, #{caption}, #{publishDate}, #{status})
            """)
    void insert(SocialPost post);

    @Update("""
            UPDATE social_post
            SET title = #{title}, caption = #{caption}, publish_date = #{publishDate}, status = #{status},
                last_updated = now()
            WHERE post_id = #{postId}
            """)
    void update(SocialPost post);

    @Update("UPDATE social_post SET last_updated = now() WHERE post_id = #{postId}")
    void touch(@Param("postId") UUID postId);

    @Delete("DELETE FROM social_post WHERE post_id = #{postId}")
    void delete(@Param("postId") UUID postId);

    @Delete("DELETE FROM social_post")
    void deleteAll();

    @Select("SELECT * FROM social_post WHERE post_id = #{postId}")
    SocialPost findById(@Param("postId") UUID postId);

    /** Tutti i post, dall'ultimo modificato, con il numero di media fuori dal Cestino e il primo di essi. */
    @Select("""
            SELECT p.post_id, p.title, p.status, p.publish_date,
                   (SELECT count(*) FROM social_post_media spm JOIN media m ON m.media_id = spm.media_id
                    WHERE spm.post_id = p.post_id AND m.deleted_at IS NULL) AS media_count,
                   (SELECT spm.media_id FROM social_post_media spm JOIN media m ON m.media_id = spm.media_id
                    WHERE spm.post_id = p.post_id AND m.deleted_at IS NULL
                    ORDER BY spm.position LIMIT 1) AS cover_media_id
            FROM social_post p
            ORDER BY p.last_updated DESC, p.post_id
            """)
    List<SocialPostSummaryRow> findSummaries();

    /** Media del post in ordine, anche quelli nel Cestino. */
    @Select("""
            SELECT spm.media_id, spm.position, m.deleted_at IS NOT NULL AS deleted
            FROM social_post_media spm JOIN media m ON m.media_id = spm.media_id
            WHERE spm.post_id = #{postId}
            ORDER BY spm.position
            """)
    List<SocialPostMediaRow> findMedia(@Param("postId") UUID postId);

    @Delete("DELETE FROM social_post_media WHERE post_id = #{postId}")
    void deleteMedia(@Param("postId") UUID postId);

    /** XML: inserisce i media nelle posizioni da 0 in poi, nell'ordine della lista. */
    void insertMedia(@Param("postId") UUID postId, @Param("mediaIds") List<UUID> mediaIds);

    @Select("SELECT tag_id, value FROM social_post_tag WHERE post_id = #{postId} ORDER BY tag_id, value")
    List<MediaTagValueDto> findTags(@Param("postId") UUID postId);

    @Delete("DELETE FROM social_post_tag WHERE post_id = #{postId}")
    void deleteTags(@Param("postId") UUID postId);

    /** XML */
    void insertTags(@Param("postId") UUID postId, @Param("tags") List<MediaTagValueDto> tags);

    /** XML: coppie tag/valore presenti in tutti i media indicati, esclusi i tag EXIF. */
    List<MediaTagValueDto> findCommonTags(@Param("mediaIds") List<UUID> mediaIds);

    /** XML: post in cui compaiono i media, dal più recente per data di pubblicazione. */
    List<MediaPostRow> findPostsByMediaIds(@Param("mediaIds") List<UUID> mediaIds);
}
