package it.vitalegi.pathfinder.repository;

import it.vitalegi.pathfinder.constant.MediaAssetType;
import it.vitalegi.pathfinder.dto.AddMediaAssetDto;
import it.vitalegi.pathfinder.dto.MediaAssetDto;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.jooq.DSLContext;
import org.jooq.Record;

import java.util.List;
import java.util.UUID;

import static it.vitalegi.pathfinder.generated.jooq.Tables.MEDIA_ASSET;

@ApplicationScoped
public class MediaAssetRepository {

    @Inject
    DSLContext dsl;

    public void insert(AddMediaAssetDto dto) {
        dsl.insertInto(MEDIA_ASSET) //
                .set(MEDIA_ASSET.MEDIA_ASSET_ID, dto.mediaAssetId()) //
                .set(MEDIA_ASSET.MEDIA_ASSET_TYPE, dto.mediaAssetType()) //
                .set(MEDIA_ASSET.ASSET_KIND, dto.assetKind()) //
                .set(MEDIA_ASSET.MEDIA_ID, dto.mediaId()) //
                .set(MEDIA_ASSET.WIDTH, dto.width()) //
                .set(MEDIA_ASSET.HEIGHT, dto.height()) //
                .set(MEDIA_ASSET.SIZE_BYTES, dto.sizeBytes()) //
                .set(MEDIA_ASSET.CONTENT_TYPE, dto.contentType()) //
                .set(MEDIA_ASSET.STORAGE_PATH, dto.storagePath()) //
                .execute();
    }

    public void update(UUID mediaAssetId, AddMediaAssetDto dto) {
        dsl.update(MEDIA_ASSET) //

                .set(MEDIA_ASSET.MEDIA_ASSET_TYPE, dto.mediaAssetType()) //
                .set(MEDIA_ASSET.ASSET_KIND, dto.assetKind()) //
                .set(MEDIA_ASSET.WIDTH, dto.width()) //
                .set(MEDIA_ASSET.HEIGHT, dto.height()) //
                .set(MEDIA_ASSET.SIZE_BYTES, dto.sizeBytes()) //
                .set(MEDIA_ASSET.CONTENT_TYPE, dto.contentType()) //
                .set(MEDIA_ASSET.STORAGE_PATH, dto.storagePath()) //


                .where(MEDIA_ASSET.MEDIA_ASSET_ID.eq(mediaAssetId)).execute();
    }

    public void deleteById(UUID mediaAssetId) {
        dsl.deleteFrom(MEDIA_ASSET).where(MEDIA_ASSET.MEDIA_ASSET_ID.eq(mediaAssetId)).execute();
    }

    public void deleteByMediaId(UUID mediaId) {
        dsl.deleteFrom(MEDIA_ASSET).where(MEDIA_ASSET.MEDIA_ID.eq(mediaId)).execute();
    }

    public List<MediaAssetDto> findByMediaIdsAndType(List<UUID> mediaIds, MediaAssetType type) {
        return dsl.selectFrom(MEDIA_ASSET) //
                .where( //
                        MEDIA_ASSET.MEDIA_ID.in(mediaIds) //
                                .and(MEDIA_ASSET.MEDIA_ASSET_TYPE.eq(type)) //
                ).fetch().map(this::toMediaAsset);
    }

    private MediaAssetDto toMediaAsset(Record r) {
        return new MediaAssetDto( //
                r.get(MEDIA_ASSET.MEDIA_ID), //
                r.get(MEDIA_ASSET.MEDIA_ASSET_ID), //
                r.get(MEDIA_ASSET.MEDIA_ASSET_TYPE), //
                r.get(MEDIA_ASSET.ASSET_KIND), //
                r.get(MEDIA_ASSET.WIDTH), //
                r.get(MEDIA_ASSET.HEIGHT), //
                r.get(MEDIA_ASSET.SIZE_BYTES), //
                r.get(MEDIA_ASSET.CONTENT_TYPE), //
                r.get(MEDIA_ASSET.STORAGE_PATH), //
                null//
        );
    }
}