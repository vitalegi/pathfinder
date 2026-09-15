package it.vitalegi.pathfinder.service;

import it.vitalegi.pathfinder.constant.MediaTagValueType;
import it.vitalegi.pathfinder.dto.AddMediaAssetDto;
import it.vitalegi.pathfinder.dto.AddMediaDto;
import it.vitalegi.pathfinder.dto.AddMediaTagValueDto;
import it.vitalegi.pathfinder.dto.AddTagDto;
import it.vitalegi.pathfinder.dto.MediaAssetIngestionDto;
import it.vitalegi.pathfinder.dto.MediaIngestionDto;
import it.vitalegi.pathfinder.dto.MediaTagIngestionDto;
import it.vitalegi.pathfinder.generated.jooq.tables.pojos.Media;
import it.vitalegi.pathfinder.repository.MediaAssetRepository;
import it.vitalegi.pathfinder.repository.MediaRepository;
import it.vitalegi.pathfinder.repository.MediaTagValueRepository;
import it.vitalegi.pathfinder.repository.TagRepository;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import org.jboss.logging.Logger;

import java.util.UUID;


@ApplicationScoped
public class MediaIngestionService {

    @Inject
    Logger log;
    @Inject
    MediaRepository mediaRepository;
    @Inject
    MediaAssetRepository mediaAssetRepository;
    @Inject
    TagRepository tagRepository;
    @Inject
    MediaTagValueRepository mediaTagValueRepository;

    @Transactional
    public void ingest(MediaIngestionDto dto) {
        var existing = mediaRepository.findBySha256(dto.sha256());
        final UUID mediaId = existing.map(Media::mediaId).orElseGet(UUID::randomUUID);

        if (existing.isPresent()) {
            mediaAssetRepository.deleteByMediaId(mediaId);
            mediaTagValueRepository.deleteByMediaId(mediaId);
            mediaRepository.update(mediaId, toAddMediaDto(mediaId, dto));
            log.infof("Update media for %s", dto.fileName());
        } else {
            mediaRepository.insert(toAddMediaDto(mediaId, dto));
            log.infof("Insert media for %s", dto.fileName());
        }

        dto.tags().forEach(tagDto -> {
            var tagId = tagRepository.findId(tagDto.source(), tagDto.namespace(), tagDto.name())
                    .orElseGet(() -> insertTag(tagDto));
            mediaTagValueRepository.insert(toAddMediaTagValueDto(mediaId, tagId, tagDto));
        });
        dto.mediaAssets().forEach(assetDto -> {
            mediaAssetRepository.insert(toAddMediaAssetDto(mediaId, assetDto));
            log.infof("Insert media asset on %s (%s): %s", mediaId, assetDto.assetKind(), assetDto.storagePath());
        });
    }

    private AddMediaDto toAddMediaDto(UUID mediaId, MediaIngestionDto dto) {
        return new AddMediaDto( //
                mediaId, //
                dto.fileName(), //
                dto.mediaType(), //
                dto.gpsLatitude(), //
                dto.gpsLongitude(), //
                dto.gpsAltitude(), //
                dto.takenAt(), //
                dto.width(), //
                dto.height(), //
                dto.fileSize(), //
                dto.durationMilliseconds(), //
                dto.contentType(), //
                dto.sha256(), //
                dto.pipelineVersion() //
        );
    }

    private UUID insertTag(MediaTagIngestionDto tagDto) {
        var tagId = UUID.randomUUID();
        tagRepository.insert(new AddTagDto( //
                tagId, //
                tagDto.source(), //
                tagDto.namespace(), //
                tagDto.name() //
        ));
        return tagId;
    }

    private AddMediaTagValueDto toAddMediaTagValueDto(UUID mediaId, UUID tagId, MediaTagIngestionDto tagDto) {
        return new AddMediaTagValueDto( //
                UUID.randomUUID(), //
                mediaId, //
                tagId, //
                MediaTagValueType.AUTOMATIC, //
                tagDto.value() //
        );
    }

    private AddMediaAssetDto toAddMediaAssetDto(UUID mediaId, MediaAssetIngestionDto assetDto) {
        return new AddMediaAssetDto( //
                UUID.randomUUID(), //
                mediaId, //
                assetDto.mediaAssetType(), //
                assetDto.assetKind(), //
                assetDto.width(), //
                assetDto.height(), //
                assetDto.sizeBytes(), //
                assetDto.contentType(), //
                assetDto.storagePath() //
        );
    }
}