package it.vitalegi.pathfinder.service;

import it.vitalegi.pathfinder.constant.MediaTagValueType;
import it.vitalegi.pathfinder.dto.AddMediaAssetDto;
import it.vitalegi.pathfinder.dto.AddMediaDto;
import it.vitalegi.pathfinder.dto.AddMediaTagValueDto;
import it.vitalegi.pathfinder.dto.MediaAssetIngestionDto;
import it.vitalegi.pathfinder.dto.MediaIngestionDto;
import it.vitalegi.pathfinder.dto.MediaTagIngestionDto;
import it.vitalegi.pathfinder.model.Media;
import it.vitalegi.pathfinder.repository.MediaAssetRepository;
import it.vitalegi.pathfinder.repository.MediaRepository;
import it.vitalegi.pathfinder.repository.MediaTagValueRepository;
import it.vitalegi.pathfinder.repository.PurgedMediaRepository;
import it.vitalegi.pathfinder.repository.TagRepository;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import org.jboss.logging.Logger;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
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

    @Inject
    PurgedMediaRepository purgedMediaRepository;

    @Inject
    MediaFileStore mediaFileStore;

    /**
     * Inserisce o aggiorna il media. Un media nel Cestino resta nel Cestino; un contenuto eliminato definitivamente
     * non torna: si ignora il manifest e si tolgono i file appena caricati, se nessun asset li usa.
     */
    @Transactional
    public void ingest(MediaIngestionDto dto) {
        if (purgedMediaRepository.isPurged(dto.sha256())) {
            log.infof("Skip %s: the content was purged from the trash", dto.fileName());
            mediaFileStore.deleteUnused(dto.mediaAssets().stream().map(MediaAssetIngestionDto::storagePath).toList());
            return;
        }
        var existing = mediaRepository.findBySha256(dto.sha256());
        final UUID mediaId = existing.map(Media::mediaId).orElseGet(UUID::randomUUID);

        if (existing.isPresent()) {
            mediaAssetRepository.deleteByMediaId(mediaId);
            // I tag inseriti a mano (USER_INPUT) sopravvivono a una nuova ingestion
            // dello stesso file: si sostituiscono solo quelli generati automaticamente.
            mediaTagValueRepository.deleteByMediaIdAndEntrySource(mediaId, MediaTagValueType.AUTOMATIC);
            mediaRepository.update(mediaId, toAddMediaDto(mediaId, dto));
            log.infof("Update media for %s", dto.fileName());
        } else {
            mediaRepository.insert(toAddMediaDto(mediaId, dto));
            log.infof("Insert media for %s", dto.fileName());
        }

        // Coppie (tag, valore) già presenti come USER_INPUT: un duplicato violerebbe
        // il vincolo UNIQUE(media_id, tag_id, value), e il valore manuale ha la precedenza.
        // Anche i valori automatici tolti a mano dall'app non vanno rimessi.
        Set<String> existingValues = mediaTagValueRepository.findRemovedKeys(mediaId);
        mediaTagValueRepository.findByMediaIds(List.of(mediaId)) //
                .forEach(t -> existingValues.add(t.tagId() + "|" + t.value()));
        dto.tags().forEach(tagDto -> {
            var tagId = tagRepository.findOrInsertTag(tagDto.source(), tagDto.namespace(), tagDto.name());
            if (existingValues.add(tagId + "|" + tagDto.value())) {
                mediaTagValueRepository.insert(toAddMediaTagValueDto(mediaId, tagId, tagDto));
            }
        });
        dto.mediaAssets().forEach(assetDto -> {
            mediaAssetRepository.insert(toAddMediaAssetDto(mediaId, assetDto));
            log.infof("Insert media asset on %s (%s): %s", mediaId, assetDto.assetKind(), assetDto.storagePath());
        });
    }

    private AddMediaDto toAddMediaDto(UUID mediaId, MediaIngestionDto dto) {
        boolean noPosition = isNoPosition(dto.gpsLatitude(), dto.gpsLongitude());
        return new AddMediaDto( //
                mediaId, //
                dto.fileName(), //
                dto.mediaType(), //
                noPosition ? null : dto.gpsLatitude(), //
                noPosition ? null : dto.gpsLongitude(), //
                noPosition ? null : dto.gpsAltitude(), //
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

    /**
     * GPS 0/0: alcune fotocamere (es. Pixel) lo scrivono quando non hanno il segnale. Non è una posizione vera; vale
     * anche per i manifest già preparati prima della correzione dell'ingestion.
     */
    static boolean isNoPosition(Double latitude, Double longitude) {
        return latitude != null && longitude != null && latitude == 0 && longitude == 0;
    }
}
