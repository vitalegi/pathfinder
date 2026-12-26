package it.vitalegi.pathfinder.util;

import it.vitalegi.pathfinder.constant.Kind;
import it.vitalegi.pathfinder.constant.MediaAssetType;
import it.vitalegi.pathfinder.constant.MediaTagValueType;
import it.vitalegi.pathfinder.constant.TagSourceType;
import it.vitalegi.pathfinder.dto.AddMediaAssetDto;
import it.vitalegi.pathfinder.dto.AddMediaDto;
import it.vitalegi.pathfinder.dto.AddMediaTagValueDto;
import it.vitalegi.pathfinder.dto.AddTagDto;
import it.vitalegi.pathfinder.repository.MediaAssetRepository;
import it.vitalegi.pathfinder.repository.MediaRepository;
import it.vitalegi.pathfinder.repository.MediaTagValueRepository;
import it.vitalegi.pathfinder.repository.SocialPostRepository;
import it.vitalegi.pathfinder.repository.TagRepository;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.time.Instant;
import java.util.UUID;

@ApplicationScoped
public class MediaUtil {
    @Inject
    MediaRepository mediaRepository;
    @Inject
    MediaAssetRepository mediaAssetRepository;
    @Inject
    TagRepository tagRepository;
    @Inject
    MediaTagValueRepository mediaTagValueRepository;
    @Inject
    SocialPostRepository socialPostRepository;

    public void cleanup() {
        socialPostRepository.deleteAll();
        mediaRepository.deleteAll();
        tagRepository.deleteAll();
    }

    public UUID insertMedia() {
        return insertMedia(Kind.IMAGE, UUID.randomUUID().toString(), Instant.now());
    }

    public UUID insertMedia(Kind kind, String filename, Instant takenAt) {
        return insertMedia(UUID.randomUUID(), kind, filename, takenAt);
    }

    /** Con un id scelto dal test, per le query che dipendono dall'ordine degli id. */
    public UUID insertMedia(UUID mediaId) {
        return insertMedia(mediaId, Kind.IMAGE, mediaId.toString(), Instant.now());
    }

    private UUID insertMedia(UUID mediaId, Kind kind, String filename, Instant takenAt) {
        var media = new AddMediaDto(mediaId, filename, kind, 10.0, 15.0, 20.0, takenAt, 30, 40, 1_000L, 50, kind.equals(Kind.IMAGE) ? "image/jpeg" : "video/mp4", UUID.randomUUID().toString(), 1);
        mediaRepository.insert(media);
        return media.mediaId();
    }


    /** Media scattato nella posizione indicata (null, null: senza posizione). */
    public UUID insertMediaAt(Double latitude, Double longitude, Kind kind, Instant takenAt) {
        var mediaId = insertMedia(kind, UUID.randomUUID().toString(), takenAt);
        mediaRepository.updateGps(mediaId, latitude, longitude, null);
        return mediaId;
    }

    public void insertAsset(UUID mediaId, MediaAssetType mediaAssetType, Kind assetKind, String storagePath) {
        var asset = new AddMediaAssetDto(UUID.randomUUID(), mediaId, mediaAssetType, assetKind, 10, 20, 500L, "image/jpeg", storagePath);
        mediaAssetRepository.insert(asset);
    }

    public UUID insertTag(TagSourceType source, String namespace, String name) {
        var tag = new AddTagDto(UUID.randomUUID(), source, namespace, name);
        tagRepository.insert(tag);
        return tag.tagId();
    }

    public void insertMediaTagValue(UUID mediaId, UUID tagId, MediaTagValueType entrySource, String value) {
        var mediaTagValue = new AddMediaTagValueDto(UUID.randomUUID(), mediaId, tagId, entrySource, value);
        mediaTagValueRepository.insert(mediaTagValue);
    }
}
