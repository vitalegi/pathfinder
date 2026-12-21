package it.vitalegi.pathfinder.mapper;

import it.vitalegi.pathfinder.constant.MediaAssetType;
import it.vitalegi.pathfinder.dto.AddMediaAssetDto;
import it.vitalegi.pathfinder.dto.MediaAssetDto;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;
import java.util.UUID;

/** Query statiche in annotazione; quelle con SQL dinamico in {@code MediaAssetMapper.xml}. */
@Mapper
public interface MediaAssetMapper {

    @Insert("""
            INSERT INTO media_asset (media_asset_id, media_asset_type, asset_kind, media_id, width, height,
                                     size_bytes, content_type, storage_path)
            VALUES (#{mediaAssetId}, #{mediaAssetType}, #{assetKind}, #{mediaId}, #{width}, #{height},
                    #{sizeBytes}, #{contentType}, #{storagePath})
            """)
    void insert(AddMediaAssetDto asset);

    @Update("""
            UPDATE media_asset SET
                media_asset_type = #{asset.mediaAssetType},
                asset_kind = #{asset.assetKind},
                width = #{asset.width},
                height = #{asset.height},
                size_bytes = #{asset.sizeBytes},
                content_type = #{asset.contentType},
                storage_path = #{asset.storagePath}
            WHERE media_asset_id = #{mediaAssetId}
            """)
    void update(@Param("mediaAssetId") UUID mediaAssetId, @Param("asset") AddMediaAssetDto asset);

    @Delete("DELETE FROM media_asset WHERE media_asset_id = #{mediaAssetId}")
    void deleteById(@Param("mediaAssetId") UUID mediaAssetId);

    @Select("SELECT count(*) FROM media_asset WHERE storage_path = #{storagePath}")
    int countByStoragePath(@Param("storagePath") String storagePath);

    @Delete("DELETE FROM media_asset WHERE media_id = #{mediaId}")
    void deleteByMediaId(@Param("mediaId") UUID mediaId);

    /** XML: lista di id. {@code url} è sempre null: l'URL firmato lo aggiunge il service. */
    List<MediaAssetDto> findByMediaIds(@Param("mediaIds") List<UUID> mediaIds);

    /** XML: lista di id. {@code url} è sempre null. */
    List<MediaAssetDto> findByMediaIdsAndType(@Param("mediaIds") List<UUID> mediaIds, @Param("type") MediaAssetType type);
}
