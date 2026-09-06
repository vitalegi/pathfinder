package it.vitalegi.pathfinder.dto;

import it.vitalegi.pathfinder.constant.MediaType;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record MediaSummaryDto( //
                               UUID mediaId, //
                               String filename, //
                               MediaType type, //
                               Double gpsLatitude, //
                               Double gpsLongitude, //
                               Double gpsAltitude, //
                               Instant takenAt, //
                               Integer width, //
                               Integer height, //
                               Long sizeBytes, //
                               Integer durationMilliseconds, //
                               String contentType, //
                               List<MediaAssetDto> assets //
) {
}