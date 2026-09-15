package it.vitalegi.pathfinder.repository;

import it.vitalegi.pathfinder.dto.AddMediaAssetDto;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.jooq.DSLContext;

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
}