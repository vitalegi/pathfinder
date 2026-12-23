package it.vitalegi.pathfinder.dto;

import it.vitalegi.pathfinder.constant.Kind;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record MediaSummaryDto( //
                               UUID mediaId, //
                               String filename, //
                               Kind kind, //
                               Double gpsLatitude, //
                               Double gpsLongitude, //
                               Double gpsAltitude, //
                               Instant takenAt, //
                               Integer width, //
                               Integer height, //
                               Long sizeBytes, //
                               Integer durationMilliseconds, //
                               String contentType, //
                               List<MediaAssetDto> assets, //
                               List<MediaTagValueDto> tags, //
                               Instant deletedAt, // solo per i media nel Cestino
                               boolean interesting, // segnato come candidato per i social
                               List<MediaPostRefDto> posts // post per i social in cui compare, dal più recente
) {
}