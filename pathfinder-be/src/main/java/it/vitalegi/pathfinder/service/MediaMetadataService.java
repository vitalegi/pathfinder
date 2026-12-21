package it.vitalegi.pathfinder.service;

import it.vitalegi.pathfinder.constant.MediaTagValueType;
import it.vitalegi.pathfinder.constant.TagSourceType;
import it.vitalegi.pathfinder.dto.AddMediaTagValueDto;
import it.vitalegi.pathfinder.dto.MediaSummaryDto;
import it.vitalegi.pathfinder.dto.MediaTagDto;
import it.vitalegi.pathfinder.dto.UpdateMediaMetadataRequest;
import it.vitalegi.pathfinder.dto.UpdateMediaMetadataRequest.Gps;
import it.vitalegi.pathfinder.dto.UpdateMediaMetadataRequest.TagValue;
import it.vitalegi.pathfinder.repository.MediaRepository;
import it.vitalegi.pathfinder.repository.MediaTagValueRepository;
import it.vitalegi.pathfinder.repository.TagRepository;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.BadRequestException;
import jakarta.ws.rs.NotFoundException;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Modifica dei metadati dall'app. Data e posizione cambiate a mano non vengono più riscritte dall'ingestion; i valori
 * aggiunti sono {@code USER_INPUT}, quelli automatici tolti vengono ricordati così l'ingestion non li rimette. I tag
 * del namespace EXIF non si toccano.
 */
@ApplicationScoped
public class MediaMetadataService {

    static final String EXIF_NAMESPACE = "EXIF";

    @Inject
    MediaRepository mediaRepository;
    @Inject
    MediaTagValueRepository mediaTagValueRepository;
    @Inject
    TagRepository tagRepository;
    @Inject
    MediaService mediaService;

    @Transactional
    public MediaSummaryDto update(UUID mediaId, UpdateMediaMetadataRequest request) {
        validate(request);
        var media = mediaRepository.findById(mediaId).filter(m -> m.deletedAt() == null) //
                .orElseThrow(() -> new NotFoundException("Media " + mediaId + " not found"));

        if (!request.takenAt().equals(media.takenAt())) {
            mediaRepository.updateTakenAt(mediaId, request.takenAt());
        }
        var gps = request.gps() == null ? new Gps(null, null, null) : request.gps();
        if (!Objects.equals(gps.latitude(), media.gpsLatitude()) || !Objects.equals(gps.longitude(), media.gpsLongitude())
                || !Objects.equals(gps.altitude(), media.gpsAltitude())) {
            mediaRepository.updateGps(mediaId, gps.latitude(), gps.longitude(), gps.altitude());
        }
        updateTags(mediaId, request.tags() == null ? List.of() : request.tags());

        return mediaService.toSummaries(List.of(mediaRepository.findById(mediaId).orElseThrow())).getFirst();
    }

    private void updateTags(UUID mediaId, List<TagValue> requested) {
        Map<String, MediaTagDto> current = new LinkedHashMap<>();
        mediaTagValueRepository.findByMediaIds(List.of(mediaId)).stream() //
                .filter(t -> !EXIF_NAMESPACE.equals(t.namespace())) //
                .forEach(t -> current.put(key(t.tagId(), t.value()), t));

        Map<String, TagValue> wanted = new LinkedHashMap<>();
        for (var tag : requested) {
            var tagId = resolveTagId(tag);
            var value = tag.value().trim();
            wanted.put(key(tagId, value), new TagValue(tagId, null, null, value));
        }

        current.forEach((key, tag) -> {
            if (wanted.containsKey(key)) {
                return;
            }
            mediaTagValueRepository.deleteValue(mediaId, tag.tagId(), tag.value());
            if (tag.entrySource() == MediaTagValueType.AUTOMATIC) {
                mediaTagValueRepository.markRemoved(mediaId, tag.tagId(), tag.value());
            }
        });
        wanted.forEach((key, tag) -> {
            if (current.containsKey(key)) {
                return;
            }
            mediaTagValueRepository.unmarkRemoved(mediaId, tag.tagId(), tag.value());
            mediaTagValueRepository.insert(new AddMediaTagValueDto(UUID.randomUUID(), mediaId, tag.tagId(), //
                    MediaTagValueType.USER_INPUT, tag.value()));
        });
    }

    /** Tag esistente (per id) o nuovo tag dell'utente (namespace e nome). */
    private UUID resolveTagId(TagValue tag) {
        if (tag.tagId() != null) {
            var existing = tagRepository.findById(tag.tagId()) //
                    .orElseThrow(() -> new BadRequestException("Unknown tag " + tag.tagId()));
            if (EXIF_NAMESPACE.equals(existing.namespace())) {
                throw new BadRequestException("EXIF tags cannot be edited");
            }
            return existing.tagId();
        }
        return tagRepository.findOrInsertTag(TagSourceType.USER, tag.namespace().trim(), tag.name().trim());
    }

    private static void validate(UpdateMediaMetadataRequest request) {
        if (request == null || request.takenAt() == null) {
            throw new BadRequestException("takenAt is required");
        }
        var gps = request.gps();
        if (gps != null) {
            if (gps.latitude() == null || gps.longitude() == null) {
                throw new BadRequestException("gps needs latitude and longitude");
            }
            if (Math.abs(gps.latitude()) > 90 || Math.abs(gps.longitude()) > 180) {
                throw new BadRequestException("gps out of range");
            }
        }
        for (var tag : request.tags() == null ? List.<TagValue>of() : request.tags()) {
            if (tag == null || isBlank(tag.value())) {
                throw new BadRequestException("tag values must not be blank");
            }
            if (tag.tagId() == null) {
                if (isBlank(tag.namespace()) || isBlank(tag.name())) {
                    throw new BadRequestException("a new tag needs namespace and name");
                }
                if (EXIF_NAMESPACE.equalsIgnoreCase(tag.namespace().trim())) {
                    throw new BadRequestException("EXIF tags cannot be edited");
                }
            }
        }
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private static String key(UUID tagId, String value) {
        return tagId + "|" + value;
    }
}
