package it.vitalegi.pathfinder.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import it.vitalegi.pathfinder.constant.MediaTagValueType;
import it.vitalegi.pathfinder.dto.MediaAssetIngestionDto;
import it.vitalegi.pathfinder.dto.MediaIngestionDto;
import it.vitalegi.pathfinder.dto.MediaTagIngestionDto;
import it.vitalegi.pathfinder.entity.MediaAssetEntity;
import it.vitalegi.pathfinder.entity.MediaEntity;
import it.vitalegi.pathfinder.entity.MediaTagValueEntity;
import it.vitalegi.pathfinder.entity.TagEntity;
import it.vitalegi.pathfinder.mapper.MediaAssetMapper;
import it.vitalegi.pathfinder.mapper.MediaMapper;
import it.vitalegi.pathfinder.mapper.MediaTagValueMapper;
import it.vitalegi.pathfinder.mapper.TagMapper;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import org.jboss.logging.Logger;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;


@ApplicationScoped
public class MediaIngestionService {

    @Inject
    Logger log;
    @Inject
    MediaMapper mediaMapper;
    @Inject
    MediaAssetMapper mediaAssetMapper;
    @Inject
    TagMapper tagMapper;
    @Inject
    MediaTagValueMapper mediaTagValueMapper;

    @Transactional
    public void ingest(MediaIngestionDto dto) {
        if (dto.mediaAssets() == null || dto.mediaAssets().isEmpty()) {
            throw new IllegalArgumentException("Missing media assets");
        }
        var existing = mediaMapper.selectOne(Wrappers.lambdaQuery(MediaEntity.class).eq(MediaEntity::getSha256, dto.sha256()));
        var entity = existing != null ? existing : new MediaEntity();
        if (existing != null) {
            mediaAssetMapper.delete(Wrappers.lambdaQuery(MediaAssetEntity.class).eq(MediaAssetEntity::getMediaId, existing.getMediaId()));
            var tags = mediaTagValueMapper.delete(Wrappers.lambdaQuery(MediaTagValueEntity.class).eq(MediaTagValueEntity::getMediaId, existing.getMediaId()));
            log.infof("Deleted %s tags for %s", tags, existing.getMediaId());

            mapDtoToEntity(entity, dto);

            log.infof("Update media for %s", dto.fileName());
            mediaMapper.updateById(entity);
        } else {
            entity.setMediaId(UUID.randomUUID());
            entity.setCreateDate(Instant.now());

            mapDtoToEntity(entity, dto);

            log.infof("Insert media for %s", dto.fileName());
            mediaMapper.insert(entity);
        }

        dto.tags().forEach(tagDto -> {
            UUID tagId = Optional.ofNullable(findTagId(tagDto)).orElseGet(() -> insertTag(tagDto));
            insertTagValue(entity.getMediaId(), tagId, tagDto);
        });
        dto.mediaAssets().forEach(assetDto -> insertMediaAsset(entity.getMediaId(), assetDto));
    }

    private void mapDtoToEntity(MediaEntity entity, MediaIngestionDto dto) {
        entity.setFilename(dto.fileName());
        entity.setKind(dto.mediaType());
        entity.setGpsLatitude(dto.gpsLatitude());
        entity.setGpsLongitude(dto.gpsLongitude());
        entity.setGpsAltitude(dto.gpsAltitude());
        entity.setWidth(dto.width());
        entity.setHeight(dto.height());
        entity.setSizeBytes(dto.fileSize());
        entity.setDurationMilliseconds(dto.durationMilliseconds());
        entity.setContentType(dto.contentType());
        entity.setTakenAt(dto.takenAt());
        entity.setLastUpdated(Instant.now());
        entity.setSha256(dto.sha256());
        entity.setPipelineVersion(dto.pipelineVersion());
    }

    private MediaAssetEntity insertMediaAsset(UUID mediaId, MediaAssetIngestionDto dto) {
        var entity = new MediaAssetEntity();
        entity.setMediaAssetId(UUID.randomUUID());
        entity.setMediaAssetType(dto.mediaAssetType());
        entity.setAssetKind(dto.assetKind());
        entity.setMediaId(mediaId);
        entity.setWidth(dto.width());
        entity.setHeight(dto.height());
        entity.setSizeBytes(dto.sizeBytes());
        entity.setContentType(dto.contentType());
        entity.setStoragePath(dto.storagePath());
        mediaAssetMapper.insert(entity);
        log.infof("Insert media asset on %s (%s): %s", mediaId, entity.getAssetKind(), entity.getStoragePath());
        return entity;
    }

    private UUID findTagId(MediaTagIngestionDto dto) {
        var tags = tagMapper //
                .selectList(Wrappers.lambdaQuery(TagEntity.class) //
                        .eq(TagEntity::getSource, dto.source()) //
                        .eq(TagEntity::getNamespace, dto.namespace()) //
                        .eq(TagEntity::getName, dto.name()) //
                );
        if (tags.isEmpty()) {
            return null;
        }
        return tags.getFirst().getTagId();
    }

    private UUID insertTag(MediaTagIngestionDto dto) {
        var tag = new TagEntity();
        tag.setTagId(UUID.randomUUID());
        tag.setSource(dto.source());
        tag.setNamespace(dto.namespace());
        tag.setName(dto.name());
        tagMapper.insert(tag);
        return tag.getTagId();
    }

    private void insertTagValue(UUID mediaId, UUID tagId, MediaTagIngestionDto dto) {
        var entity = new MediaTagValueEntity();
        entity.setMediaTagId(UUID.randomUUID());
        entity.setMediaId(mediaId);
        entity.setTagId(tagId);
        entity.setEntrySource(MediaTagValueType.AUTOMATIC);
        entity.setValue(dto.value());
        mediaTagValueMapper.insert(entity);
    }
}
